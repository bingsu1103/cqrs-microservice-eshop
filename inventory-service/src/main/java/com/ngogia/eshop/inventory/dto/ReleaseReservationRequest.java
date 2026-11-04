package com.ngogia.eshop.inventory.dto;

import jakarta.validation.constraints.Size;

public record ReleaseReservationRequest(@Size(max = 500) String reason) {
}
