package it.datafinance.scrape_engine.adapter.in.web.product.mapper;

import it.datafinance.scrape_engine.adapter.in.web.product.dto.LastScrapeDto;
import it.datafinance.scrape_engine.adapter.in.web.product.dto.ProductDto;
import it.datafinance.scrape_engine.adapter.in.web.product.dto.RejectedProductDto;
import it.datafinance.scrape_engine.adapter.in.web.product.dto.ScrapeSubmissionResponseDto;
import it.datafinance.scrape_engine.application.port.in.ScrapeSubmission;
import it.datafinance.scrape_engine.domain.model.CatalogProduct;
import it.datafinance.scrape_engine.domain.model.Product;
import it.datafinance.scrape_engine.domain.model.ProductScrape;
import org.springframework.stereotype.Component;

@Component
public class ProductDtoMapper {

  public ProductDto toDto(CatalogProduct catalogProduct) {
    Product product = catalogProduct.product();
    ProductScrape scrape = catalogProduct.lastScrape();
    return new ProductDto(
        product.issuer().name(),
        product.isin(),
        product.name(),
        product.kidUrl().toString(),
        product.sourceId(),
        catalogProduct.active(),
        catalogProduct.firstSeenAt(),
        catalogProduct.lastListedAt(),
        catalogProduct.updatedAt(),
        scrape == null
            ? null
            : new LastScrapeDto(
                scrape.status().name(),
                scrape.errorMessage(),
                scrape.extractionId(),
                scrape.runId(),
                scrape.scrapedAt()));
  }

  public ScrapeSubmissionResponseDto toDto(ScrapeSubmission submission) {
    return new ScrapeSubmissionResponseDto(
        submission.runId(),
        submission.accepted(),
        submission.rejected().stream()
            .map(rejected -> new RejectedProductDto(rejected.isin(), rejected.reason().name()))
            .toList());
  }
}
