package com.ngogia.eshop.catalog.query.projection;

import com.ngogia.eshop.catalog.command.event.TaxonomyCreatedEvent;
import com.ngogia.eshop.catalog.command.event.TaxonomyStatusChangedEvent;
import com.ngogia.eshop.catalog.command.event.TaxonomyUpdatedEvent;
import com.ngogia.eshop.catalog.query.data.TaxonomyView;
import com.ngogia.eshop.catalog.query.data.TaxonomyViewRepository;
import com.ngogia.eshop.catalog.query.model.TaxonomyResponse;
import com.ngogia.eshop.catalog.query.queries.GetTaxonomyBySlugQuery;
import com.ngogia.eshop.catalog.query.queries.ListTaxonomiesQuery;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.SequenceNumber;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@ProcessingGroup("catalog-taxonomy-projection")
public class TaxonomyProjection {

    private final TaxonomyViewRepository repository;

    public TaxonomyProjection(TaxonomyViewRepository repository) {
        this.repository = repository;
    }

    @EventHandler
    public void on(TaxonomyCreatedEvent event, @SequenceNumber long sequenceNumber) {
        if (repository.existsById(event.taxonomyId())) {
            return;
        }
        repository.save(new TaxonomyView(
                event.taxonomyId(), event.type(), event.name(), event.slug(), event.status(), sequenceNumber,
                event.occurredAt(), event.occurredAt()
        ));
    }

    @EventHandler
    public void on(TaxonomyUpdatedEvent event, @SequenceNumber long sequenceNumber) {
        TaxonomyView current = required(event.taxonomyId());
        if (current.aggregateVersion() >= sequenceNumber) {
            return;
        }
        repository.save(new TaxonomyView(
                current.taxonomyId(), current.type(), event.name(), current.slug(), current.status(), sequenceNumber,
                current.createdAt(), event.occurredAt()
        ));
    }

    @EventHandler
    public void on(TaxonomyStatusChangedEvent event, @SequenceNumber long sequenceNumber) {
        TaxonomyView current = required(event.taxonomyId());
        if (current.aggregateVersion() >= sequenceNumber) {
            return;
        }
        repository.save(new TaxonomyView(
                current.taxonomyId(), current.type(), current.name(), current.slug(), event.status(), sequenceNumber,
                current.createdAt(), event.occurredAt()
        ));
    }

    @QueryHandler
    public List<TaxonomyResponse> handle(ListTaxonomiesQuery query) {
        List<TaxonomyView> views = query.requiredStatus() == null
                ? repository.findAllByTypeOrderByName(query.type())
                : repository.findAllByTypeAndStatusOrderByName(query.type(), query.requiredStatus());
        return views.stream().map(TaxonomyResponse::from).toList();
    }

    @QueryHandler
    public Optional<TaxonomyResponse> handle(GetTaxonomyBySlugQuery query) {
        return repository.findByTypeAndSlugAndStatus(query.type(), query.slug(), query.requiredStatus())
                .map(TaxonomyResponse::from);
    }

    private TaxonomyView required(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalStateException("Taxonomy projection is missing: " + id));
    }
}
