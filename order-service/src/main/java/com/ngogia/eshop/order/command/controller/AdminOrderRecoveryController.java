package com.ngogia.eshop.order.command.controller;

import com.ngogia.eshop.order.command.command.StartOrderCancellationCommand;
import com.ngogia.eshop.order.command.model.OrderCommandResponse;
import com.ngogia.eshop.order.command.model.OrderRecoveryRequest;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/orders")
public class AdminOrderRecoveryController {
    private final CommandGateway commands;
    private final Clock clock;

    public AdminOrderRecoveryController(CommandGateway commands, Clock clock) {
        this.commands = commands;
        this.clock = clock;
    }

    @PostMapping("/{orderId}/force-cancel")
    public OrderCommandResponse forceCancel(@PathVariable UUID orderId,
                                            @Valid @RequestBody OrderRecoveryRequest request) {
        commands.sendAndWait(new StartOrderCancellationCommand(orderId, request.reason(), clock.instant()));
        return new OrderCommandResponse(orderId, false);
    }
}
