package com.advayy.backend.config;

import com.advayy.backend.model.Store;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mapping.context.MappingContext;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.GeoSpatialIndexType;
import org.springframework.data.mongodb.core.index.GeospatialIndex;
import org.springframework.data.mongodb.core.index.IndexDefinition;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.index.IndexResolver;
import org.springframework.data.mongodb.core.index.MongoPersistentEntityIndexResolver;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoPersistentEntity;
import org.springframework.data.mongodb.core.mapping.MongoPersistentProperty;
import org.springframework.stereotype.Component;

/**
 * Ensures MongoDB @Indexed and @GeoSpatialIndexed definitions exist when the application boots
 * without failing startup on pre-existing equivalent index names.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MongoIndexConfig {

    private final MongoTemplate mongoTemplate;

    /**
     * Resolves and creates declared indexes across all mapped @Document entities at startup.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void initIndicesAfterStartup() {
        MappingContext<? extends MongoPersistentEntity<?>, MongoPersistentProperty> mappingContext =
                mongoTemplate.getConverter().getMappingContext();
        IndexResolver resolver = new MongoPersistentEntityIndexResolver(mappingContext);

        for (MongoPersistentEntity<?> entity : mappingContext.getPersistentEntities()) {
            if (!entity.isAnnotationPresent(Document.class)) {
                continue;
            }
            IndexOperations indexOps = mongoTemplate.indexOps(entity.getType());
            for (IndexDefinition indexDefinition : resolver.resolveIndexFor(entity.getType())) {
                try {
                    indexOps.createIndex(indexDefinition);
                } catch (DataAccessException ex) {
                    log.debug("Skipping/deferring index creation on {}: {}",
                            entity.getType().getSimpleName(), ex.getMessage());
                }
            }
        }
        ensureStoreLocationIndex(mongoTemplate);
    }

    /**
     * Ensures the 2dsphere index exists on Store.location for $geoNear queries.
     */
    public static void ensureStoreLocationIndex(MongoTemplate template) {
        if (template == null) {
            return;
        }
        try {
            template.indexOps(Store.class).createIndex(
                    new GeospatialIndex("location").typed(GeoSpatialIndexType.GEO_2DSPHERE)
            );
        } catch (DataAccessException ex) {
            log.debug("Store 2dsphere index check completed with notice: {}", ex.getMessage());
        }
    }
}
