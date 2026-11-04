package com.ngogia.eshop.catalog.command.controller;

import com.ngogia.eshop.catalog.command.command.CreateTaxonomyCommand;
import com.ngogia.eshop.catalog.command.model.CreateTaxonomyRequest;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class TaxonomyCommandControllerTest {
    @Test
    void createsBrandThroughCommandGateway() {
        CommandGateway gateway = mock(CommandGateway.class);
        TaxonomyCommandController controller = new TaxonomyCommandController(
                gateway, Clock.fixed(Instant.parse("2026-11-04T09:00:00Z"), ZoneOffset.UTC)
        );

        var result = controller.createBrand(new CreateTaxonomyRequest("Logitech", "logitech"));

        assertThat(result.getStatusCode().value()).isEqualTo(201);
        assertThat(result.getBody()).isNotNull();
        verify(gateway).sendAndWait(isA(CreateTaxonomyCommand.class));
    }
}
