package com.ngogia.eshop.catalog.query.projection;

import com.mongodb.MongoNamespace;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.RenameCollectionOptions;
import org.junit.jupiter.api.Test;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CatalogProjectionRebuildServiceTest {

    @Test
    void restoresLiveCollectionWhenShadowRenameFails() {
        MongoTemplate mongo = mock(MongoTemplate.class);
        MongoDatabase database = mock(MongoDatabase.class);
        MongoCollection<Document> live = mock(MongoCollection.class);
        MongoCollection<Document> shadow = mock(MongoCollection.class);
        MongoCollection<Document> backup = mock(MongoCollection.class);
        when(mongo.getDb()).thenReturn(database);
        when(database.getName()).thenReturn("catalog_read");
        when(mongo.collectionExists("live")).thenReturn(true);
        when(mongo.collectionExists("backup")).thenReturn(true);
        when(mongo.getCollection("live")).thenReturn(live);
        when(mongo.getCollection("shadow")).thenReturn(shadow);
        when(mongo.getCollection("backup")).thenReturn(backup);
        doThrow(new IllegalStateException("rename failed"))
                .when(shadow).renameCollection(any(MongoNamespace.class), any(RenameCollectionOptions.class));
        CatalogProjectionRebuildService service = new CatalogProjectionRebuildService(null, null, mongo);

        assertThatThrownBy(() -> service.swap("live", "shadow", "backup"))
                .hasMessage("rename failed");

        verify(backup).renameCollection(
                eq(new MongoNamespace("catalog_read", "live")),
                any(RenameCollectionOptions.class)
        );
    }
}
