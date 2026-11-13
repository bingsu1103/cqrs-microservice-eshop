package com.ngogia.eshop.notification.integration;

import com.ngogia.eshop.notification.service.NotificationIngestionService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(name = "eshop.notification.consumer-enabled", havingValue = "true")
public class NotificationEventConsumer {
    private final ObjectMapper mapper;
    private final NotificationIngestionService ingestion;

    public NotificationEventConsumer(ObjectMapper mapper, NotificationIngestionService ingestion) {
        this.mapper = mapper;
        this.ingestion = ingestion;
    }

    @KafkaListener(topics = {"${eshop.notification.order-topic}", "${eshop.notification.payment-topic}"},
            groupId = "${eshop.notification.consumer-group:notification-service-v1}")
    public void consume(String payload) throws Exception {
        ingestion.ingest(mapper.readValue(payload, NotificationEventV1.class));
    }
}
