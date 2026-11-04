package com.ngogia.eshop.catalog.command.aggregate;

import com.ngogia.eshop.catalog.command.command.ChangeTaxonomyStatusCommand;
import com.ngogia.eshop.catalog.command.command.CreateTaxonomyCommand;
import com.ngogia.eshop.catalog.command.command.UpdateTaxonomyCommand;
import com.ngogia.eshop.catalog.command.event.TaxonomyCreatedEvent;
import com.ngogia.eshop.catalog.command.event.TaxonomyStatusChangedEvent;
import com.ngogia.eshop.catalog.command.event.TaxonomyUpdatedEvent;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import com.ngogia.eshop.catalog.shared.model.TaxonomyType;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

@Aggregate
public class TaxonomyAggregate {

    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");

    @AggregateIdentifier
    private UUID taxonomyId;
    private TaxonomyType type;
    private ProductStatus status;

    protected TaxonomyAggregate() {
    }

    @CommandHandler
    public TaxonomyAggregate(CreateTaxonomyCommand command) {
        validateIdentity(command.taxonomyId(), command.type(), command.occurredAt());
        String name = requireName(command.name());
        String slug = Objects.requireNonNull(command.slug(), "Taxonomy slug is required").trim().toLowerCase();
        if (!SLUG_PATTERN.matcher(slug).matches()) {
            throw new IllegalArgumentException("Taxonomy slug must use lowercase letters, numbers and hyphens");
        }
        AggregateLifecycle.apply(new TaxonomyCreatedEvent(
                command.taxonomyId(), command.type(), name, slug, ProductStatus.DRAFT, command.occurredAt()
        ));
    }

    @CommandHandler
    public void handle(UpdateTaxonomyCommand command) {
        validateIdentity(command.taxonomyId(), command.type(), command.occurredAt());
        assertType(command.type());
        if (status == ProductStatus.ARCHIVED) {
            throw new IllegalStateException("Archived taxonomy cannot be updated");
        }
        AggregateLifecycle.apply(new TaxonomyUpdatedEvent(
                command.taxonomyId(), type, requireName(command.name()), command.occurredAt()
        ));
    }

    @CommandHandler
    public void handle(ChangeTaxonomyStatusCommand command) {
        validateIdentity(command.taxonomyId(), command.type(), command.occurredAt());
        assertType(command.type());
        ProductStatus next = Objects.requireNonNull(command.status(), "Taxonomy status is required");
        if (status == next) {
            return;
        }
        if (status == ProductStatus.ARCHIVED
                || status == ProductStatus.DRAFT && next != ProductStatus.ACTIVE && next != ProductStatus.ARCHIVED
                || status == ProductStatus.ACTIVE && next != ProductStatus.ARCHIVED) {
            throw new IllegalStateException("Invalid taxonomy status transition");
        }
        AggregateLifecycle.apply(new TaxonomyStatusChangedEvent(
                command.taxonomyId(), type, next, command.occurredAt()
        ));
    }

    @EventSourcingHandler
    public void on(TaxonomyCreatedEvent event) {
        taxonomyId = event.taxonomyId();
        type = event.type();
        status = event.status();
    }

    @EventSourcingHandler
    public void on(TaxonomyStatusChangedEvent event) {
        status = event.status();
    }

    @EventSourcingHandler
    public void on(TaxonomyUpdatedEvent event) {
        // Name is not needed to enforce future aggregate invariants.
    }

    private void assertType(TaxonomyType requestedType) {
        if (type != requestedType) {
            throw new IllegalArgumentException("Taxonomy type does not match aggregate");
        }
    }

    private static void validateIdentity(UUID id, TaxonomyType type, Instant occurredAt) {
        Objects.requireNonNull(id, "Taxonomy id is required");
        Objects.requireNonNull(type, "Taxonomy type is required");
        Objects.requireNonNull(occurredAt, "Occurred time is required");
    }

    private static String requireName(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Taxonomy name is required");
        }
        return value.trim();
    }
}
