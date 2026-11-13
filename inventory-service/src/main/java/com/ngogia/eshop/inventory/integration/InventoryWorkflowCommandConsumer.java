package com.ngogia.eshop.inventory.integration;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(name = "eshop.inventory.command-consumer-enabled", havingValue = "true")
public class InventoryWorkflowCommandConsumer {
    private final ObjectMapper mapper;
    private final InventoryWorkflowService service;

    public InventoryWorkflowCommandConsumer(ObjectMapper mapper, InventoryWorkflowService service) {
        this.mapper = mapper;
        this.service = service;
    }

    @KafkaListener(topics = "${eshop.inventory.command-topic}",
            groupId = "${eshop.inventory.command-group-id:inventory-service-v1}")
    public void consume(String payload) throws Exception {
        service.handle(mapper.readValue(payload, InventoryWorkflowCommandV1.class));
    }
}
