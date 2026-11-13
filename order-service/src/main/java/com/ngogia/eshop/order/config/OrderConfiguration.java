package com.ngogia.eshop.order.config;

import com.ngogia.eshop.order.command.data.OrderIdempotencyKeyRepository;
import com.ngogia.eshop.order.query.data.OrderViewRepository;
import org.axonframework.common.Registration;
import org.axonframework.common.jdbc.PersistenceExceptionResolver;
import org.axonframework.common.jpa.EntityManagerProvider;
import org.axonframework.common.transaction.TransactionManager;
import org.axonframework.config.ConfigurerModule;
import org.axonframework.eventhandling.PropagatingErrorHandler;
import org.axonframework.eventsourcing.eventstore.EmbeddedEventStore;
import org.axonframework.eventsourcing.eventstore.EventStorageEngine;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.axonframework.eventsourcing.eventstore.jpa.JpaEventStorageEngine;
import org.axonframework.serialization.Serializer;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

import java.time.Clock;

@Configuration
@EnableJpaRepositories(basePackageClasses = {
        OrderIdempotencyKeyRepository.class,
        com.ngogia.eshop.order.saga.OrderWorkflowOutboxRepository.class,
        com.ngogia.eshop.order.integration.OrderIntegrationInboxRepository.class,
        com.ngogia.eshop.order.notification.OrderNotificationContextRepository.class,
        com.ngogia.eshop.order.notification.OrderNotificationOutboxRepository.class
})
@EnableMongoRepositories(basePackageClasses = OrderViewRepository.class)
public class OrderConfiguration {
    @Bean
    Clock orderClock() {
        return Clock.systemUTC();
    }

    @Bean(destroyMethod = "cancel")
    Registration orderIdempotencyRegistration(
            org.axonframework.commandhandling.CommandBus commandBus,
            com.ngogia.eshop.order.command.data.OrderIdempotencyInterceptor interceptor) {
        return commandBus.registerHandlerInterceptor(interceptor);
    }

    @Bean
    ConfigurerModule orderProjectionErrorHandler() {
        return configurer -> configurer.eventProcessing()
                .registerSubscribingEventProcessor("order-notification-outbox")
                .registerListenerInvocationErrorHandler(
                        "order-projection", ignored -> PropagatingErrorHandler.instance());
    }

    @Bean
    EventStorageEngine eventStorageEngine(
            Serializer defaultSerializer,
            PersistenceExceptionResolver persistenceExceptionResolver,
            @Qualifier("eventSerializer") Serializer eventSerializer,
            org.axonframework.config.Configuration configuration,
            EntityManagerProvider entityManagerProvider,
            TransactionManager transactionManager) {
        return JpaEventStorageEngine.builder()
                .snapshotSerializer(defaultSerializer)
                .upcasterChain(configuration.upcasterChain())
                .persistenceExceptionResolver(persistenceExceptionResolver)
                .eventSerializer(eventSerializer)
                .snapshotFilter(configuration.snapshotFilter())
                .entityManagerProvider(entityManagerProvider)
                .transactionManager(transactionManager)
                .build();
    }

    @Bean(name = "eventStore", destroyMethod = "shutDown")
    EventStore eventStore(EventStorageEngine storageEngine) {
        return EmbeddedEventStore.builder().storageEngine(storageEngine).build();
    }
}
