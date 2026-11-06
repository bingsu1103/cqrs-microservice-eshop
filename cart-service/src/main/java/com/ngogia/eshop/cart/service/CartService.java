package com.ngogia.eshop.cart.service;

import com.ngogia.eshop.cart.client.CatalogClient;
import com.ngogia.eshop.cart.client.CatalogProduct;
import com.ngogia.eshop.cart.client.DownstreamServiceUnavailable;
import com.ngogia.eshop.cart.client.InsufficientCartStock;
import com.ngogia.eshop.cart.client.InventoryClient;
import com.ngogia.eshop.cart.client.ProductUnavailable;
import com.ngogia.eshop.cart.client.SkuUnavailable;
import com.ngogia.eshop.cart.domain.CartItem;
import com.ngogia.eshop.cart.dto.CartResponse;
import com.ngogia.eshop.cart.dto.CartValidationResponse;
import com.ngogia.eshop.cart.dto.CartValidationResponse.IssueCode;
import com.ngogia.eshop.cart.dto.CartValidationResponse.ValidationIssue;
import com.ngogia.eshop.cart.repository.CartRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class CartService {
    private final CartRepository carts;
    private final CatalogClient catalog;
    private final InventoryClient inventory;
    private final Clock clock;
    private final int maxDistinctItems;
    private final int maxQuantityPerItem;

    public CartService(CartRepository carts,
                       CatalogClient catalog,
                       InventoryClient inventory,
                       Clock clock,
                       @Value("${eshop.cart.max-distinct-items}") int maxDistinctItems,
                       @Value("${eshop.cart.max-quantity-per-item}") int maxQuantityPerItem) {
        this.carts = carts;
        this.catalog = catalog;
        this.inventory = inventory;
        this.clock = clock;
        this.maxDistinctItems = maxDistinctItems;
        this.maxQuantityPerItem = maxQuantityPerItem;
    }

    public CartResponse get(String ownerId) {
        return CartResponse.from(carts.find(ownerId));
    }

    public CartResponse add(String ownerId, UUID productId, UUID skuId, int quantity) {
        CatalogProduct product = catalog.getActiveProduct(productId);
        CatalogProduct.CatalogSku sku = product.requireSku(skuId);
        long available = inventory.availability(skuId).available();
        CartItem snapshot = new CartItem(product.productId(), sku.skuId(), product.name(), sku.code(),
                sku.optionValues(), sku.priceAmount(), sku.currency(), product.primaryImage(), quantity,
                product.version());
        return CartResponse.from(carts.mutate(ownerId, current -> {
            var changed = current.put(snapshot, maxDistinctItems, maxQuantityPerItem);
            int resultingQuantity = changed.items().get(skuId).quantity();
            if (resultingQuantity > available) {
                throw new InsufficientCartStock(skuId, resultingQuantity, available);
            }
            return changed;
        }));
    }

    public CartResponse updateQuantity(String ownerId, UUID skuId, int quantity) {
        var currentItem = carts.find(ownerId).items().get(skuId);
        if (currentItem == null) {
            throw new com.ngogia.eshop.cart.domain.CartRuleViolation("Cart item not found for SKU " + skuId);
        }
        CatalogProduct product = catalog.getActiveProduct(currentItem.productId());
        product.requireSku(skuId);
        long available = inventory.availability(skuId).available();
        if (quantity > available) throw new InsufficientCartStock(skuId, quantity, available);
        return CartResponse.from(carts.mutate(ownerId,
                cart -> cart.setQuantity(skuId, quantity, maxQuantityPerItem)));
    }

    public CartResponse remove(String ownerId, UUID skuId) {
        return CartResponse.from(carts.mutate(ownerId, cart -> cart.remove(skuId)));
    }

    public void clear(String ownerId) {
        carts.delete(ownerId);
    }

    public CartValidationResponse validateForCheckout(String ownerId) {
        var cart = carts.find(ownerId);
        var issues = new ArrayList<ValidationIssue>();
        if (cart.items().isEmpty()) {
            issues.add(new ValidationIssue(null, null, IssueCode.EMPTY_CART, "Cart is empty"));
        }
        for (CartItem item : cart.items().values()) {
            validateItem(item, issues);
        }
        return new CartValidationResponse(issues.isEmpty(), CartResponse.from(cart), List.copyOf(issues),
                clock.instant());
    }

    private void validateItem(CartItem item, ArrayList<ValidationIssue> issues) {
        try {
            CatalogProduct product = catalog.getActiveProduct(item.productId());
            CatalogProduct.CatalogSku sku = product.requireSku(item.skuId());
            if (sku.priceAmount() != item.unitPrice() || !sku.currency().equals(item.currency())) {
                issues.add(issue(item, IssueCode.PRICE_CHANGED,
                        "Current price is %d %s".formatted(sku.priceAmount(), sku.currency())));
            }
            long available = inventory.availability(item.skuId()).available();
            if (available < item.quantity()) {
                issues.add(issue(item, IssueCode.INSUFFICIENT_STOCK,
                        "Requested %d, available %d".formatted(item.quantity(), available)));
            }
        } catch (ProductUnavailable exception) {
            issues.add(issue(item, IssueCode.PRODUCT_UNAVAILABLE, exception.getMessage()));
        } catch (SkuUnavailable exception) {
            issues.add(issue(item, IssueCode.SKU_UNAVAILABLE, exception.getMessage()));
        } catch (DownstreamServiceUnavailable exception) {
            issues.add(issue(item, IssueCode.DOWNSTREAM_UNAVAILABLE, exception.getMessage()));
        }
    }

    private ValidationIssue issue(CartItem item, IssueCode code, String detail) {
        return new ValidationIssue(item.productId(), item.skuId(), code, detail);
    }
}
