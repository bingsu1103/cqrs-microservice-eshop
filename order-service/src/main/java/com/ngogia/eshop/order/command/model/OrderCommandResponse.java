package com.ngogia.eshop.order.command.model;

import java.util.UUID;

public record OrderCommandResponse(UUID orderId, boolean idempotentReplay) {}
