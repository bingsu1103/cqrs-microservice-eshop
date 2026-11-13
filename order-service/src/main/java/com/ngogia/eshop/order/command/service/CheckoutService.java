package com.ngogia.eshop.order.command.service;

import com.ngogia.eshop.order.command.client.CartClient;
import com.ngogia.eshop.order.command.client.CheckoutCartRejected;
import com.ngogia.eshop.order.command.command.PlaceOrderCommand;
import com.ngogia.eshop.order.command.data.DuplicateCheckout;
import com.ngogia.eshop.order.command.data.OrderIdempotencyKeyRepository;
import com.ngogia.eshop.order.command.model.OrderCommandResponse;
import com.ngogia.eshop.order.command.model.OrderLineSnapshot;
import com.ngogia.eshop.order.command.model.ShippingAddress;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
public class CheckoutService {
    private final CartClient cartClient;
    private final OrderIdempotencyKeyRepository idempotencyKeys;
    private final CommandGateway commandGateway;
    private final Clock clock;
    private final long shippingFee;

    public CheckoutService(CartClient cartClient, OrderIdempotencyKeyRepository idempotencyKeys,
                           CommandGateway commandGateway, Clock clock,
                           @Value("${eshop.checkout.shipping-fee}") long shippingFee) {
        if (shippingFee < 0) throw new IllegalArgumentException("Shipping fee cannot be negative");
        this.cartClient = cartClient;
        this.idempotencyKeys = idempotencyKeys;
        this.commandGateway = commandGateway;
        this.clock = clock;
        this.shippingFee = shippingFee;
    }

    public OrderCommandResponse checkout(String customerId, String recipientEmail, String idempotencyKey,
                                         ShippingAddress address, String bearerToken, String correlationId) {
        validateKey(idempotencyKey);
        var existing = idempotencyKeys.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey);
        if (existing.isPresent()) return new OrderCommandResponse(existing.get().orderId(), true);

        var validation = cartClient.validate(bearerToken, correlationId);
        if (!validation.valid() || validation.cart() == null || validation.cart().items().isEmpty()) {
            String detail = validation.issues() == null ? "Cart is not valid for checkout"
                    : validation.issues().stream().map(issue -> issue.code() + ": " + issue.detail())
                    .reduce((first, second) -> first + "; " + second).orElse("Cart is not valid for checkout");
            throw new CheckoutCartRejected(detail);
        }

        UUID orderId = UUID.randomUUID();
        var lines = validation.cart().items().stream().map(item -> new OrderLineSnapshot(
                item.productId(), item.skuId(), item.productName(), item.skuCode(), item.optionValues(),
                item.unitPrice(), item.currency(), item.quantity())).toList();
        var command = new PlaceOrderCommand(orderId, orderNumber(orderId), customerId, recipientEmail, idempotencyKey,
                lines, address, shippingFee, 0, clock.instant());
        try {
            commandGateway.sendAndWait(command);
            return new OrderCommandResponse(orderId, false);
        } catch (RuntimeException exception) {
            DuplicateCheckout duplicate = findDuplicate(exception);
            if (duplicate != null) return new OrderCommandResponse(duplicate.existingOrderId(), true);
            throw exception;
        }
    }

    OrderCommandResponse checkout(String customerId, String idempotencyKey, ShippingAddress address,
                                  String bearerToken, String correlationId) {
        return checkout(customerId, "unknown@eshop.invalid", idempotencyKey, address, bearerToken, correlationId);
    }

    private String orderNumber(UUID orderId) {
        String date = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC)
                .format(DateTimeFormatter.BASIC_ISO_DATE);
        return "ORD-" + date + "-" + orderId.toString().substring(0, 8).toUpperCase();
    }

    private static void validateKey(String value) {
        if (value == null || value.isBlank() || value.length() > 128) {
            throw new IllegalArgumentException("Idempotency-Key must contain 1 to 128 characters");
        }
    }

    private static DuplicateCheckout findDuplicate(Throwable exception) {
        Throwable current = exception;
        while (current != null) {
            if (current instanceof DuplicateCheckout duplicate) return duplicate;
            current = current.getCause();
        }
        return null;
    }
}
