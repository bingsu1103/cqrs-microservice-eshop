package com.ngogia.eshop.inventory.service;

import com.ngogia.eshop.inventory.event.InventoryIntegrationEventV1;
import com.ngogia.eshop.inventory.event.InventoryOutboxEvent;
import com.ngogia.eshop.inventory.repository.InventoryOutboxRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
public class InventoryOutboxService {

    private final InventoryOutboxRepository repository;
    private final ObjectMapper objectMapper;
    private final String topic;

    public InventoryOutboxService(InventoryOutboxRepository repository, ObjectMapper objectMapper,
                                  @Value("${eshop.outbox.relay.topic}") String topic) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.topic = topic;
    }

    public void append(InventoryIntegrationEventV1 event) {
        try {
            repository.save(new InventoryOutboxEvent(event, topic, objectMapper.writeValueAsString(event)));
        } catch (JacksonException exception) {
            throw new IllegalStateException("Cannot serialize inventory integration event", exception);
        }
    }
}
