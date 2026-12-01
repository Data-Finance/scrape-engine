package it.datafinance.scrape_engine.adapter.out.persistence.product_staging.mapper;

import it.datafinance.scrape_engine.adapter.out.persistence.product_staging.document.ProductStagingDocument;
import it.datafinance.scrape_engine.domain.model.ProductEvent;
import it.datafinance.scrape_engine.domain.model.ProductScrape;
import org.springframework.stereotype.Component;

@Component
public class ProductStagingDocumentMapper {

  public ProductStagingDocument toDocument(ProductEvent event) {
    return switch (event) {
      case ProductEvent.Listed listed ->
          new ProductStagingDocument(
              null,
              ProductStagingDocument.LISTED,
              listed.runId(),
              listed.issuer().name(),
              listed.product().isin(),
              listed.product().name(),
              listed.product().kidUrl().toString(),
              listed.product().sourceId(),
              null,
              null,
              null,
              listed.occurredAt());
      case ProductEvent.Scraped scraped -> {
        ProductScrape scrape = scraped.scrape();
        yield new ProductStagingDocument(
            null,
            ProductStagingDocument.SCRAPED,
            scrape.runId(),
            scraped.issuer().name(),
            scraped.isin(),
            null,
            null,
            null,
            scrape.status().name(),
            scrape.errorMessage(),
            scrape.extractionId(),
            scrape.scrapedAt());
      }
      case ProductEvent.ListingCompleted completed ->
          new ProductStagingDocument(
              null,
              ProductStagingDocument.LISTING_COMPLETED,
              completed.runId(),
              completed.issuer().name(),
              null,
              null,
              null,
              null,
              null,
              null,
              null,
              completed.occurredAt());
    };
  }
}
