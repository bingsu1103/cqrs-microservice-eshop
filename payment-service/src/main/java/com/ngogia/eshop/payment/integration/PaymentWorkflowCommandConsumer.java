package com.ngogia.eshop.payment.integration;

import com.ngogia.eshop.payment.service.PaymentWorkflowService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(name = "eshop.payment.command-consumer-enabled", havingValue = "true")
public class PaymentWorkflowCommandConsumer {
    private final ObjectMapper mapper;
    private final PaymentWorkflowService service;

    public PaymentWorkflowCommandConsumer(ObjectMapper mapper, PaymentWorkflowService service) {
        this.mapper = mapper;
        this.service = service;
    }

    @KafkaListener(topics = "${eshop.payment.command-topic}")
    public void consume(String payload) throws Exception {
        service.handle(mapper.readValue(payload, WorkflowCommandV1.class));
    }
}
