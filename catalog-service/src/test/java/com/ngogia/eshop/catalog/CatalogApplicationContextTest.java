package com.ngogia.eshop.catalog;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import com.ngogia.eshop.catalog.query.data.TaxonomyViewRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:catalog;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.flyway.enabled=true",
        "spring.data.mongodb.auto-index-creation=false",
        "axon.eventhandling.processors.catalog-product-projection.mode=subscribing",
        "axon.eventhandling.processors.catalog-taxonomy-projection.mode=subscribing"
})
class CatalogApplicationContextTest {

    @MockitoBean
    TaxonomyViewRepository taxonomyViewRepository;

    @Test
    void startsWithEmbeddedAxonAndJpaEventStore() {
        // Context startup verifies Axon, JPA mappings and Spring Boot compatibility.
    }
}
