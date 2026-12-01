package it.datafinance.scrape_engine.adapter.out.persistence.product_staging;

import it.datafinance.scrape_engine.adapter.out.persistence.product_staging.document.ProductStagingDocument;
import it.datafinance.scrape_engine.adapter.out.persistence.product_staging.mapper.ProductStagingDocumentMapper;
import it.datafinance.scrape_engine.application.port.out.ProductStaging;
import it.datafinance.scrape_engine.domain.model.ProductEvent;
import java.util.List;
import org.springframework.data.mongodb.core.BulkOperations.BulkMode;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.stereotype.Component;

/**
 * Inserts the events in one ordered bulk write: if one fails, the ones after it are not stored, so
 * a completion event never lands without the listing before it.
 */
@Component
class MongoProductStaging implements ProductStaging {

  private final MongoOperations mongo;
  private final ProductStagingDocumentMapper mapper;

  MongoProductStaging(MongoOperations mongo, ProductStagingDocumentMapper mapper) {
    this.mongo = mongo;
    this.mapper = mapper;
  }

  @Override
  public void append(List<ProductEvent> events) {
    if (events.isEmpty()) {
      return;
    }
    mongo
        .bulkOps(BulkMode.ORDERED, ProductStagingDocument.class)
        .insert(events.stream().map(mapper::toDocument).toList())
        .execute();
  }
}
