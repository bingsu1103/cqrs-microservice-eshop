package com.ngogia.eshop.catalog.query.projection;

import com.ngogia.eshop.catalog.command.event.TaxonomyCreatedEvent;
import com.ngogia.eshop.catalog.command.event.TaxonomyStatusChangedEvent;
import com.ngogia.eshop.catalog.command.event.TaxonomyUpdatedEvent;
import com.ngogia.eshop.catalog.query.data.TaxonomyView;
import com.ngogia.eshop.catalog.query.data.TaxonomyViewRepository;
import com.ngogia.eshop.catalog.query.queries.GetTaxonomyBySlugQuery;
import com.ngogia.eshop.catalog.query.queries.ListTaxonomiesQuery;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import com.ngogia.eshop.catalog.shared.model.TaxonomyType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TaxonomyProjectionTest {
    private static final UUID ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-11-04T09:00:00Z");

    @Test
    void projectsEventsIdempotentlyAndServesQueries() {
        TaxonomyViewRepository repository = mock(TaxonomyViewRepository.class);
        TaxonomyProjection projection = new TaxonomyProjection(repository);
        TaxonomyCreatedEvent created = new TaxonomyCreatedEvent(
                ID, TaxonomyType.CATEGORY, "Keyboard", "keyboard", ProductStatus.DRAFT, NOW
        );

        projection.on(created, 0);
        verify(repository).save(new TaxonomyView(
                ID, TaxonomyType.CATEGORY, "Keyboard", "keyboard", ProductStatus.DRAFT, 0, NOW, NOW
        ));

        TaxonomyView current = new TaxonomyView(
                ID, TaxonomyType.CATEGORY, "Keyboard", "keyboard", ProductStatus.DRAFT, 0, NOW, NOW
        );
        when(repository.findById(ID)).thenReturn(Optional.of(current));
        projection.on(new TaxonomyUpdatedEvent(ID, TaxonomyType.CATEGORY, "Keyboards", NOW.plusSeconds(1)), 1);
        projection.on(new TaxonomyStatusChangedEvent(
                ID, TaxonomyType.CATEGORY, ProductStatus.ACTIVE, NOW.plusSeconds(2)
        ), 2);

        TaxonomyView active = new TaxonomyView(
                ID, TaxonomyType.CATEGORY, "Keyboards", "keyboard", ProductStatus.ACTIVE,
                2, NOW, NOW.plusSeconds(2)
        );
        when(repository.findAllByTypeAndStatusOrderByName(TaxonomyType.CATEGORY, ProductStatus.ACTIVE))
                .thenReturn(List.of(active));
        when(repository.findByTypeAndSlugAndStatus(
                TaxonomyType.CATEGORY, "keyboard", ProductStatus.ACTIVE
        )).thenReturn(Optional.of(active));

        assertThat(projection.handle(new ListTaxonomiesQuery(
                TaxonomyType.CATEGORY, ProductStatus.ACTIVE
        ))).singleElement().extracting(response -> response.name()).isEqualTo("Keyboards");
        assertThat(projection.handle(new GetTaxonomyBySlugQuery(
                TaxonomyType.CATEGORY, "keyboard", ProductStatus.ACTIVE
        ))).isPresent();
    }
}
