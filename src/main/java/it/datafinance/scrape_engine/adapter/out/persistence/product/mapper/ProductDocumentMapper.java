package it.datafinance.scrape_engine.adapter.out.persistence.product.mapper;

import it.datafinance.scrape_engine.adapter.out.persistence.product.document.LastScrapeDocument;
import it.datafinance.scrape_engine.adapter.out.persistence.product.document.ProductDocument;
import it.datafinance.scrape_engine.domain.model.CatalogProduct;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.Product;
import it.datafinance.scrape_engine.domain.model.ProductScrape;
import it.datafinance.scrape_engine.domain.model.ProductScrapeStatus;
import java.net.URI;
import org.springframework.stereotype.Component;

@Component
public class ProductDocumentMapper {

  public CatalogProduct toDomain(ProductDocument document) {
    LastScrapeDocument scrape = document.lastScrape();
    return new CatalogProduct(
        new Product(
            Issuer.valueOf(document.issuer()),
            document.isin(),
            document.name(),
            URI.create(document.kidUrl()),
            document.sourceId()),
        document.active(),
        document.firstSeenAt(),
        document.lastListedAt(),
        document.lastListedRunId(),
        scrape == null
            ? null
            : new ProductScrape(
                scrape.runId(),
                ProductScrapeStatus.valueOf(scrape.status()),
                scrape.errorMessage(),
                scrape.extractionId(),
                scrape.scrapedAt()),
        document.updatedAt());
  }
}
