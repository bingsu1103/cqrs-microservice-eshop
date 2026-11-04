package com.ngogia.eshop.catalog.command.data;

import com.ngogia.eshop.catalog.command.command.CreateProductCommand;
import com.ngogia.eshop.catalog.command.command.CreateTaxonomyCommand;
import com.ngogia.eshop.catalog.command.command.UpdateProductCommand;
import com.ngogia.eshop.catalog.shared.exception.CatalogUniquenessException;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import com.ngogia.eshop.catalog.shared.model.TaxonomyType;
import org.axonframework.commandhandling.CommandMessage;
import org.axonframework.messaging.InterceptorChain;
import org.axonframework.messaging.MessageHandlerInterceptor;
import org.axonframework.messaging.unitofwork.UnitOfWork;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.ngogia.eshop.catalog.shared.model.TaxonomyType.BRAND;
import static com.ngogia.eshop.catalog.shared.model.TaxonomyType.CATEGORY;

@Component
public class CatalogUniquenessInterceptor implements MessageHandlerInterceptor<CommandMessage<?>> {

    private final CatalogUniqueKeyRepository repository;
    private final CatalogTaxonomyStateRepository taxonomyRepository;

    public CatalogUniquenessInterceptor(
            CatalogUniqueKeyRepository repository,
            CatalogTaxonomyStateRepository taxonomyRepository
    ) {
        this.repository = repository;
        this.taxonomyRepository = taxonomyRepository;
    }

    @Override
    public Object handle(
            UnitOfWork<? extends CommandMessage<?>> unitOfWork,
            InterceptorChain interceptorChain
    ) throws Exception {
        Object command = unitOfWork.getMessage().getPayload();
        if (command instanceof CreateProductCommand create) {
            requireActiveTaxonomy(create.brandId(), BRAND);
            requireActiveTaxonomy(create.categoryId(), CATEGORY);
            reserve(CatalogUniqueKey.slug(create.slug(), create.productId()));
            create.skus().forEach(sku -> reserve(CatalogUniqueKey.sku(sku.code(), create.productId())));
        } else if (command instanceof UpdateProductCommand update) {
            requireActiveTaxonomy(update.brandId(), BRAND);
            requireActiveTaxonomy(update.categoryId(), CATEGORY);
            synchronizeSkuReservations(
                    update.productId(),
                    update.skus().stream().map(sku -> sku.code()).toList()
            );
        } else if (command instanceof CreateTaxonomyCommand create) {
            reserve(CatalogUniqueKey.taxonomySlug(
                    create.slug(), create.taxonomyId(), create.type() == BRAND
            ));
        }
        return interceptorChain.proceed();
    }

    private void requireActiveTaxonomy(UUID id, TaxonomyType expectedType) {
        CatalogTaxonomyState state = taxonomyRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(expectedType + " does not exist: " + id));
        if (state.type() != expectedType || state.status() != ProductStatus.ACTIVE) {
            throw new IllegalStateException(expectedType + " must be ACTIVE: " + id);
        }
    }

    private void synchronizeSkuReservations(UUID productId, List<String> desiredCodes) {
        Set<String> desiredKeys = new HashSet<>();
        desiredCodes.forEach(code -> desiredKeys.add(CatalogUniqueKey.sku(code, productId).uniqueKey()));

        List<CatalogUniqueKey> obsolete = repository
                .findAllByProductIdAndKeyType(productId, CatalogUniqueKey.SKU)
                .stream()
                .filter(current -> !desiredKeys.contains(current.uniqueKey()))
                .toList();
        if (!obsolete.isEmpty()) {
            repository.deleteAllInBatch(obsolete);
            repository.flush();
        }
        desiredCodes.forEach(code -> reserve(CatalogUniqueKey.sku(code, productId)));
    }

    private void reserve(CatalogUniqueKey candidate) {
        CatalogUniqueKey existing = repository.findById(candidate.uniqueKey()).orElse(null);
        if (existing != null) {
            if (!existing.productId().equals(candidate.productId())) {
                throw new CatalogUniquenessException(candidate.keyType(), candidate.normalizedValue());
            }
            return;
        }
        try {
            repository.saveAndFlush(candidate);
        } catch (DataIntegrityViolationException exception) {
            throw new CatalogUniquenessException(candidate.keyType(), candidate.normalizedValue());
        }
    }
}
