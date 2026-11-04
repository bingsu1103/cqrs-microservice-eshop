package com.ngogia.eshop.inventory.service;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class RequestMetadataTest {

    @Test
    void rejectsMissingActorOrCorrelationId() {
        assertThatIllegalArgumentException().isThrownBy(() -> new RequestMetadata(null, UUID.randomUUID()));
        assertThatIllegalArgumentException().isThrownBy(() -> new RequestMetadata(" ", UUID.randomUUID()));
        assertThatIllegalArgumentException().isThrownBy(() -> new RequestMetadata("actor", null));
    }
}
