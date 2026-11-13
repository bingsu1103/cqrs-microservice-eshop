package com.ngogia.eshop.order.command.service;

import com.ngogia.eshop.order.command.client.CartClient;
import com.ngogia.eshop.order.command.client.CartValidationSnapshot;
import com.ngogia.eshop.order.command.client.CheckoutCartRejected;
import com.ngogia.eshop.order.command.command.PlaceOrderCommand;
import com.ngogia.eshop.order.command.data.OrderIdempotencyKey;
import com.ngogia.eshop.order.command.data.OrderIdempotencyKeyRepository;
import com.ngogia.eshop.order.command.data.DuplicateCheckout;
import com.ngogia.eshop.order.command.model.ShippingAddress;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CheckoutServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-06T00:00:00Z");
    private final CartClient cart = mock(CartClient.class);
    private final OrderIdempotencyKeyRepository keys = mock(OrderIdempotencyKeyRepository.class);
    private final CommandGateway commands = mock(CommandGateway.class);
    private final CheckoutService service = new CheckoutService(
            cart, keys, commands, Clock.fixed(NOW, ZoneOffset.UTC), 30_000);

    @Test
    void createsOrderFromServerValidatedCart() {
        when(keys.findByCustomerIdAndIdempotencyKey("customer", "key-1")).thenReturn(Optional.empty());
        when(cart.validate("Bearer token", "correlation")).thenReturn(validCart());

        var result = service.checkout("customer", "buyer@example.com", "key-1", address(),
                "Bearer token", "correlation");

        assertThat(result.idempotentReplay()).isFalse();
        ArgumentCaptor<PlaceOrderCommand> captor = ArgumentCaptor.forClass(PlaceOrderCommand.class);
        verify(commands).sendAndWait(captor.capture());
        PlaceOrderCommand command = captor.getValue();
        assertThat(command.orderNumber()).startsWith("ORD-20261106-");
        assertThat(command.recipientEmail()).isEqualTo("buyer@example.com");
        assertThat(command.lines()).singleElement().satisfies(line -> {
            assertThat(line.unitPrice()).isEqualTo(1_000_000);
            assertThat(line.quantity()).isEqualTo(2);
        });
        assertThat(command.shippingFee()).isEqualTo(30_000);
    }

    @Test
    void returnsExistingOrderWithoutCallingCart() {
        UUID orderId = UUID.randomUUID();
        when(keys.findByCustomerIdAndIdempotencyKey("customer", "same-key"))
                .thenReturn(Optional.of(new OrderIdempotencyKey("customer", "same-key", orderId, NOW)));

        var result = service.checkout("customer", "same-key", address(), "Bearer token", null);

        assertThat(result).satisfies(response -> {
            assertThat(response.orderId()).isEqualTo(orderId);
            assertThat(response.idempotentReplay()).isTrue();
        });
        verify(cart, never()).validate(any(), any());
    }

    @Test
    void rejectsInvalidCartAndMalformedKey() {
        when(keys.findByCustomerIdAndIdempotencyKey("customer", "key"))
                .thenReturn(Optional.empty());
        when(cart.validate(any(), any())).thenReturn(new CartValidationSnapshot(false,
                new CartValidationSnapshot.CartSnapshot(List.of(), "VND"),
                List.of(new CartValidationSnapshot.Issue(null, null, "EMPTY_CART", "Cart is empty"))));

        assertThatThrownBy(() -> service.checkout("customer", "key", address(), "Bearer token", null))
                .isInstanceOf(CheckoutCartRejected.class).hasMessageContaining("EMPTY_CART");
        assertThatIllegalArgumentException().isThrownBy(() ->
                service.checkout("customer", " ", address(), "Bearer token", null));
    }

    @Test
    void rejectsNegativeShippingConfiguration() {
        assertThatIllegalArgumentException().isThrownBy(() -> new CheckoutService(
                cart, keys, commands, Clock.systemUTC(), -1));
    }

    @Test
    void returnsExistingOrderWhenConcurrentCommandDetectsDuplicate() {
        UUID existingOrderId = UUID.randomUUID();
        when(keys.findByCustomerIdAndIdempotencyKey("customer", "racing-key"))
                .thenReturn(Optional.empty());
        when(cart.validate(any(), any())).thenReturn(validCart());
        when(commands.sendAndWait(any())).thenThrow(
                new IllegalStateException("command failed", new DuplicateCheckout(existingOrderId)));

        var result = service.checkout("customer", "racing-key", address(), "Bearer token", null);

        assertThat(result.orderId()).isEqualTo(existingOrderId);
        assertThat(result.idempotentReplay()).isTrue();
    }

    @Test
    void propagatesUnexpectedCommandFailureAndHandlesMissingCartDetails() {
        when(keys.findByCustomerIdAndIdempotencyKey("customer", "missing-cart"))
                .thenReturn(Optional.empty());
        when(cart.validate(any(), any())).thenReturn(new CartValidationSnapshot(true, null, null));

        assertThatThrownBy(() -> service.checkout(
                "customer", "missing-cart", address(), "Bearer token", null))
                .isInstanceOf(CheckoutCartRejected.class)
                .hasMessage("Cart is not valid for checkout");

        when(keys.findByCustomerIdAndIdempotencyKey("customer", "command-error"))
                .thenReturn(Optional.empty());
        when(cart.validate(any(), any())).thenReturn(validCart());
        when(commands.sendAndWait(any())).thenThrow(new IllegalStateException("unexpected"));

        assertThatThrownBy(() -> service.checkout(
                "customer", "command-error", address(), "Bearer token", null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("unexpected");
    }

    @Test
    void rejectsNullAndOversizedIdempotencyKeys() {
        assertThatIllegalArgumentException().isThrownBy(() ->
                service.checkout("customer", null, address(), "Bearer token", null));
        assertThatIllegalArgumentException().isThrownBy(() ->
                service.checkout("customer", "x".repeat(129), address(), "Bearer token", null));
    }

    private CartValidationSnapshot validCart() {
        var item = new CartValidationSnapshot.Item(UUID.randomUUID(), UUID.randomUUID(),
                "Keyboard", "KB-1", Map.of("switch", "brown"), 1_000_000, "VND", 2);
        return new CartValidationSnapshot(true,
                new CartValidationSnapshot.CartSnapshot(List.of(item), "VND"), List.of());
    }

    private ShippingAddress address() {
        return new ShippingAddress("A", "0900", "Line", "", "Ward", "District", "Province", "VN");
    }
}
