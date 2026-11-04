package com.ngogia.eshop.inventory.service;

import com.ngogia.eshop.inventory.event.InventoryIntegrationEventV1;
import com.ngogia.eshop.inventory.repository.InventoryOutboxRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InventoryOutboxServiceTest {

    @Test
    void serializesAndSavesEvent() {
        InventoryOutboxRepository repository = mock(InventoryOutboxRepository.class);
        var service = new InventoryOutboxService(repository, new ObjectMapper(), "inventory.events");
        service.append(event());
        verify(repository).save(any());
    }

    @Test
    void failsTransactionWhenSerializationFails() throws Exception {
        InventoryOutboxRepository repository = mock(InventoryOutboxRepository.class);
        ObjectMapper mapper = mock(ObjectMapper.class);
        when(mapper.writeValueAsString(any())).thenThrow(new JacksonException("broken") { });
        var service = new InventoryOutboxService(repository, mapper, "inventory.events");
        assertThatThrownBy(() -> service.append(event())).isInstanceOf(IllegalStateException.class);
    }

    private InventoryIntegrationEventV1 event() {
        return new InventoryIntegrationEventV1(UUID.randomUUID(), "StockReserved", 1,
                UUID.randomUUID(), UUID.randomUUID(), Instant.now(), Map.of("quantity", 1));
    }
}
