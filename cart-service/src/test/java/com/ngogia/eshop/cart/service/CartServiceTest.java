package com.ngogia.eshop.cart.service;

import com.ngogia.eshop.cart.client.CatalogClient;
import com.ngogia.eshop.cart.client.CatalogProduct;
import com.ngogia.eshop.cart.client.DownstreamServiceUnavailable;
import com.ngogia.eshop.cart.client.InsufficientCartStock;
import com.ngogia.eshop.cart.client.InventoryAvailability;
import com.ngogia.eshop.cart.client.InventoryClient;
import com.ngogia.eshop.cart.client.ProductUnavailable;
import com.ngogia.eshop.cart.client.SkuUnavailable;
import com.ngogia.eshop.cart.domain.Cart;
import com.ngogia.eshop.cart.domain.CartRuleViolation;
import com.ngogia.eshop.cart.dto.CartValidationResponse.IssueCode;
import com.ngogia.eshop.cart.repository.CartRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CartServiceTest {
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final UUID PRODUCT = UUID.randomUUID();
    private static final UUID SKU = UUID.randomUUID();

    private InMemoryRepository repository;
    private CatalogClient catalog;
    private InventoryClient inventory;
    private CartService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryRepository();
        catalog = mock(CatalogClient.class);
        inventory = mock(InventoryClient.class);
        service = new CartService(repository, catalog, inventory,
                Clock.fixed(NOW, ZoneOffset.UTC), 50, 99);
    }

    @Test
    void addsAndAccumulatesValidatedSkuSnapshot() {
        stubAvailable(10, 100_000);

        var first = service.add("subject-a", PRODUCT, SKU, 2);
        var second = service.add("subject-a", PRODUCT, SKU, 3);

        assertThat(first.totalQuantity()).isEqualTo(2);
        assertThat(second.totalQuantity()).isEqualTo(5);
        assertThat(second.subtotalAmount()).isEqualTo(500_000);
        assertThat(second.items().getFirst().productName()).isEqualTo("Mechanical Keyboard");
        assertThat(second.items().getFirst().imageObjectKey()).isEqualTo("products/kb.webp");
    }

    @Test
    void rejectsResultingQuantityAboveAvailableWithoutChangingCart() {
        stubAvailable(3, 100_000);
        service.add("subject-a", PRODUCT, SKU, 2);

        assertThatThrownBy(() -> service.add("subject-a", PRODUCT, SKU, 2))
                .isInstanceOf(InsufficientCartStock.class)
                .hasMessageContaining("requested 4, available 3");
        assertThat(service.get("subject-a").totalQuantity()).isEqualTo(2);
    }

    @Test
    void updateRemoveAndClearRemainScopedToOwner() {
        stubAvailable(10, 100_000);
        service.add("subject-a", PRODUCT, SKU, 1);

        assertThat(service.updateQuantity("subject-a", SKU, 4).totalQuantity()).isEqualTo(4);
        assertThat(service.get("subject-b").items()).isEmpty();
        assertThat(service.remove("subject-a", SKU).items()).isEmpty();

        service.add("subject-a", PRODUCT, SKU, 1);
        service.clear("subject-a");
        assertThat(service.get("subject-a").items()).isEmpty();
    }

    @Test
    void updateRequiresExistingItemAndCurrentStock() {
        assertThatThrownBy(() -> service.updateQuantity("subject-a", SKU, 1))
                .isInstanceOf(CartRuleViolation.class);

        stubAvailable(10, 100_000);
        service.add("subject-a", PRODUCT, SKU, 1);
        when(inventory.availability(SKU)).thenReturn(new InventoryAvailability(SKU, 2, 0, 2));
        assertThatThrownBy(() -> service.updateQuantity("subject-a", SKU, 3))
                .isInstanceOf(InsufficientCartStock.class);
    }

    @Test
    void checkoutValidationReportsPriceAndStockChanges() {
        stubAvailable(10, 100_000);
        service.add("subject-a", PRODUCT, SKU, 3);
        when(catalog.getActiveProduct(PRODUCT)).thenReturn(product(120_000));
        when(inventory.availability(SKU)).thenReturn(new InventoryAvailability(SKU, 2, 0, 2));

        var validation = service.validateForCheckout("subject-a");

        assertThat(validation.valid()).isFalse();
        assertThat(validation.issues()).extracting(issue -> issue.code())
                .containsExactly(IssueCode.PRICE_CHANGED, IssueCode.INSUFFICIENT_STOCK);
        assertThat(validation.validatedAt()).isEqualTo(NOW);
    }

    @Test
    void emptyCartCannotProceedToCheckout() {
        var validation = service.validateForCheckout("subject-a");
        assertThat(validation.valid()).isFalse();
        assertThat(validation.issues()).extracting(issue -> issue.code())
                .containsExactly(IssueCode.EMPTY_CART);
    }

    @Test
    void checkoutValidationConvertsDependencyFailuresToIssues() {
        stubAvailable(10, 100_000);
        service.add("product-missing", PRODUCT, SKU, 1);
        service.add("sku-missing", PRODUCT, SKU, 1);
        service.add("dependency-down", PRODUCT, SKU, 1);

        when(catalog.getActiveProduct(PRODUCT))
                .thenThrow(new ProductUnavailable(PRODUCT))
                .thenReturn(new CatalogProduct(PRODUCT, "Keyboard", List.of(), List.of(), 1))
                .thenThrow(new DownstreamServiceUnavailable("Catalog Service", null));

        assertThat(service.validateForCheckout("product-missing").issues().getFirst().code())
                .isEqualTo(IssueCode.PRODUCT_UNAVAILABLE);
        assertThat(service.validateForCheckout("sku-missing").issues().getFirst().code())
                .isEqualTo(IssueCode.SKU_UNAVAILABLE);
        assertThat(service.validateForCheckout("dependency-down").issues().getFirst().code())
                .isEqualTo(IssueCode.DOWNSTREAM_UNAVAILABLE);
    }

    private void stubAvailable(long available, long price) {
        when(catalog.getActiveProduct(PRODUCT)).thenReturn(product(price));
        when(inventory.availability(SKU)).thenReturn(new InventoryAvailability(SKU, available, 0, available));
    }

    private CatalogProduct product(long price) {
        return new CatalogProduct(PRODUCT, "Mechanical Keyboard",
                List.of(new CatalogProduct.CatalogSku(SKU, "KB-BROWN", Map.of("switch", "brown"), price, "VND")),
                List.of(new CatalogProduct.CatalogMedia("products/other.webp", "Other", 2),
                        new CatalogProduct.CatalogMedia("products/kb.webp", "Keyboard", 1)), 7);
    }

    private static final class InMemoryRepository implements CartRepository {
        private final Map<String, Cart> carts = new HashMap<>();

        @Override
        public Cart find(String ownerId) {
            return carts.getOrDefault(ownerId, empty(ownerId));
        }

        @Override
        public Cart mutate(String ownerId, UnaryOperator<Cart> mutation) {
            Cart changed = mutation.apply(find(ownerId)).persisted(NOW, NOW.plus(Duration.ofDays(30)));
            carts.put(ownerId, changed);
            return changed;
        }

        @Override
        public void delete(String ownerId) {
            carts.remove(ownerId);
        }

        private Cart empty(String ownerId) {
            return Cart.empty(ownerId, NOW, NOW.plus(Duration.ofDays(30)));
        }
    }
}
