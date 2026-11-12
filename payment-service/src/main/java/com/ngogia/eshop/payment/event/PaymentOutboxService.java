package com.ngogia.eshop.payment.event;

import com.ngogia.eshop.payment.repository.PaymentOutboxRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
public class PaymentOutboxService {
    private final PaymentOutboxRepository repository;
    private final ObjectMapper mapper;
    private final String topic;

    public PaymentOutboxService(PaymentOutboxRepository repository, ObjectMapper mapper,
                                @Value("${eshop.payment.event-topic}") String topic) {
        this.repository = repository;
        this.mapper = mapper;
        this.topic = topic;
    }

    public void append(PaymentIntegrationEventV1 event) {
        try {
            repository.save(new PaymentOutboxEvent(event, topic, mapper.writeValueAsString(event)));
        } catch (JacksonException exception) {
            throw new IllegalStateException("Cannot serialize payment integration event", exception);
        }
    }
}
