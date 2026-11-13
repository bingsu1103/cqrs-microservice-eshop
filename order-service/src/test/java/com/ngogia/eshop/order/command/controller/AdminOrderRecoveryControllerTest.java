package com.ngogia.eshop.order.command.controller;

import com.ngogia.eshop.order.command.command.StartOrderCancellationCommand;
import com.ngogia.eshop.order.command.model.OrderRecoveryRequest;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AdminOrderRecoveryControllerTest {
    @Test
    void dispatchesOperatorCancellationWithReason() {
        UUID orderId = UUID.randomUUID();
        Instant now = Instant.parse("2026-11-13T06:00:00Z");
        CommandGateway commands = mock(CommandGateway.class);
        var controller = new AdminOrderRecoveryController(commands, Clock.fixed(now, ZoneOffset.UTC));

        var response = controller.forceCancel(orderId, new OrderRecoveryRequest("operator recovery"));

        assertThat(response.orderId()).isEqualTo(orderId);
        verify(commands).sendAndWait(new StartOrderCancellationCommand(orderId, "operator recovery", now));
    }
}
