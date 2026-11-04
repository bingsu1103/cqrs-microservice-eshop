package com.ngogia.eshop.catalog.command.aggregate;

import com.ngogia.eshop.catalog.command.command.ChangeTaxonomyStatusCommand;
import com.ngogia.eshop.catalog.command.command.CreateTaxonomyCommand;
import com.ngogia.eshop.catalog.command.command.UpdateTaxonomyCommand;
import com.ngogia.eshop.catalog.command.event.TaxonomyCreatedEvent;
import com.ngogia.eshop.catalog.command.event.TaxonomyStatusChangedEvent;
import com.ngogia.eshop.catalog.command.event.TaxonomyUpdatedEvent;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import com.ngogia.eshop.catalog.shared.model.TaxonomyType;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

class TaxonomyAggregateTest {
    private static final UUID ID = UUID.fromString("c09f4013-63fd-4e79-a247-318acff42f1a");
    private static final Instant NOW = Instant.parse("2026-11-04T09:00:00Z");
    private AggregateTestFixture<TaxonomyAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(TaxonomyAggregate.class);
    }

    @Test
    void createsDraftThenUpdatesAndActivates() {
        TaxonomyCreatedEvent created = created();
        fixture.givenNoPriorActivity()
                .when(new CreateTaxonomyCommand(ID, TaxonomyType.BRAND, " Logitech ", "logitech", NOW))
                .expectEvents(created);

        fixture.given(created)
                .when(new UpdateTaxonomyCommand(ID, TaxonomyType.BRAND, "Logitech G", NOW.plusSeconds(1)))
                .expectEvents(new TaxonomyUpdatedEvent(
                        ID, TaxonomyType.BRAND, "Logitech G", NOW.plusSeconds(1)
                ));

        fixture.given(created)
                .when(new ChangeTaxonomyStatusCommand(
                        ID, TaxonomyType.BRAND, ProductStatus.ACTIVE, NOW.plusSeconds(2)
                ))
                .expectEvents(new TaxonomyStatusChangedEvent(
                        ID, TaxonomyType.BRAND, ProductStatus.ACTIVE, NOW.plusSeconds(2)
                ));
    }

    @Test
    void rejectsInvalidSlugTypeAndArchivedMutation() {
        fixture.givenNoPriorActivity()
                .when(new CreateTaxonomyCommand(ID, TaxonomyType.BRAND, "Logitech", "Bad Slug", NOW))
                .expectExceptionMessage("Taxonomy slug must use lowercase letters, numbers and hyphens");

        fixture.given(created())
                .when(new UpdateTaxonomyCommand(ID, TaxonomyType.CATEGORY, "Mouse", NOW.plusSeconds(1)))
                .expectExceptionMessage("Taxonomy type does not match aggregate");

        fixture.given(created(), new TaxonomyStatusChangedEvent(
                        ID, TaxonomyType.BRAND, ProductStatus.ARCHIVED, NOW.plusSeconds(1)
                ))
                .when(new UpdateTaxonomyCommand(ID, TaxonomyType.BRAND, "Other", NOW.plusSeconds(2)))
                .expectExceptionMessage("Archived taxonomy cannot be updated");
    }

    @Test
    void enforcesStatusStateMachine() {
        fixture.given(created())
                .when(new ChangeTaxonomyStatusCommand(
                        ID, TaxonomyType.BRAND, ProductStatus.DRAFT, NOW.plusSeconds(1)
                ))
                .expectNoEvents();

        fixture.given(created(), new TaxonomyStatusChangedEvent(
                        ID, TaxonomyType.BRAND, ProductStatus.ACTIVE, NOW.plusSeconds(1)
                ))
                .when(new ChangeTaxonomyStatusCommand(
                        ID, TaxonomyType.BRAND, ProductStatus.DRAFT, NOW.plusSeconds(2)
                ))
                .expectExceptionMessage("Invalid taxonomy status transition");

        fixture.given(created())
                .when(new ChangeTaxonomyStatusCommand(
                        ID, TaxonomyType.BRAND, ProductStatus.ARCHIVED, NOW.plusSeconds(2)
                ))
                .expectEvents(new TaxonomyStatusChangedEvent(
                        ID, TaxonomyType.BRAND, ProductStatus.ARCHIVED, NOW.plusSeconds(2)
                ));
    }

    private TaxonomyCreatedEvent created() {
        return new TaxonomyCreatedEvent(
                ID, TaxonomyType.BRAND, "Logitech", "logitech", ProductStatus.DRAFT, NOW
        );
    }
}
