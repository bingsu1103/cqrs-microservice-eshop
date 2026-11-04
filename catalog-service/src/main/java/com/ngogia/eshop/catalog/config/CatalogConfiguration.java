package com.ngogia.eshop.catalog.config;

import org.axonframework.common.jdbc.PersistenceExceptionResolver;
import org.axonframework.commandhandling.CommandBus;
import org.axonframework.config.ConfigurerModule;
import org.axonframework.common.jpa.EntityManagerProvider;
import org.axonframework.common.Registration;
import org.axonframework.common.transaction.TransactionManager;
import org.axonframework.eventsourcing.eventstore.EmbeddedEventStore;
import org.axonframework.eventsourcing.eventstore.EventStorageEngine;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.axonframework.eventsourcing.eventstore.jpa.JpaEventStorageEngine;
import org.axonframework.eventhandling.PropagatingErrorHandler;
import org.axonframework.serialization.Serializer;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

import com.ngogia.eshop.catalog.command.data.CatalogOutboxRepository;
import com.ngogia.eshop.catalog.command.data.CatalogUniquenessInterceptor;
import com.ngogia.eshop.catalog.query.data.ProductViewRepository;

import java.time.Clock;
import java.net.URI;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
@EnableJpaRepositories(basePackageClasses = CatalogOutboxRepository.class)
@EnableMongoRepositories(basePackageClasses = ProductViewRepository.class)
public class CatalogConfiguration {

    @Bean
    Clock systemClock() {
        return Clock.systemUTC();
    }

    @Bean(destroyMethod = "close")
    S3Presigner catalogS3Presigner(
            @Value("${eshop.media.region}") String region,
            @Value("${eshop.media.endpoint:}") String endpoint,
            @Value("${eshop.media.access-key}") String accessKey,
            @Value("${eshop.media.secret-key}") String secretKey,
            @Value("${eshop.media.path-style:true}") boolean pathStyle
    ) {
        var builder = S3Presigner.builder()
                .region(Region.of(region))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(pathStyle)
                        .build());
        if (!endpoint.isBlank()) {
            if (accessKey.isBlank() || secretKey.isBlank()) {
                throw new IllegalArgumentException("S3-compatible endpoint requires access and secret keys");
            }
            builder.endpointOverride(URI.create(endpoint))
                    .credentialsProvider(StaticCredentialsProvider.create(
                            AwsBasicCredentials.create(accessKey, secretKey)
                    ));
        }
        return builder.build();
    }

    @Bean(destroyMethod = "cancel")
    Registration catalogUniquenessRegistration(
            CommandBus commandBus,
            CatalogUniquenessInterceptor interceptor
    ) {
        return commandBus.registerHandlerInterceptor(interceptor);
    }

    @Bean
    ConfigurerModule catalogCommandSideErrorHandler() {
        return configurer -> configurer.eventProcessing()
                .registerListenerInvocationErrorHandler(
                        "catalog-command-side",
                        configuration -> PropagatingErrorHandler.instance()
                );
    }

    @Bean
    EventStorageEngine eventStorageEngine(
            Serializer defaultSerializer,
            PersistenceExceptionResolver persistenceExceptionResolver,
            @Qualifier("eventSerializer") Serializer eventSerializer,
            org.axonframework.config.Configuration configuration,
            EntityManagerProvider entityManagerProvider,
            TransactionManager transactionManager
    ) {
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
        return EmbeddedEventStore.builder()
                .storageEngine(storageEngine)
                .build();
    }
}
