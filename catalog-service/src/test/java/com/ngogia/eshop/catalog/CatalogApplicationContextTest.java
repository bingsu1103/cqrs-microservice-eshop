package com.ngogia.eshop.catalog;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:catalog;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.flyway.enabled=true",
        "spring.data.mongodb.auto-index-creation=false",
        "axon.eventhandling.processors.catalog-product-projection.mode=subscribing"
})
class CatalogApplicationContextTest {

    @Test
    void startsWithEmbeddedAxonAndJpaEventStore() {
        // Context startup verifies Axon, JPA mappings and Spring Boot compatibility.
    }
}
