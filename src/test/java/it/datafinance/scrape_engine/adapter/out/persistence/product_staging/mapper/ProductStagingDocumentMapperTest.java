package it.datafinance.scrape_engine.adapter.out.persistence.product_staging.mapper;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import it.datafinance.scrape_engine.adapter.out.persistence.product_staging.document.ProductStagingDocument;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.Product;
import it.datafinance.scrape_engine.domain.model.ProductEvent;
import it.datafinance.scrape_engine.domain.model.ProductScrape;
import it.datafinance.scrape_engine.domain.model.ProductScrapeStatus;
import java.net.URI;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ProductStagingDocumentMapperTest {

  private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");

  private final ProductStagingDocumentMapper mapper = new ProductStagingDocumentMapper();

  @Test
  void should_mapListed_when_eventIsListed() {
    Product product =
        new Product(Issuer.UNICREDIT, "LU3059551591", "Fund", URI.create("https://k/a.pdf"), "42");

    ProductStagingDocument document =
        mapper.toDocument(new ProductEvent.Listed(product, "run", NOW));

    assertSoftly(softly ->
        softly
            .assertThat(document)
            .isEqualTo(
                new ProductStagingDocument(
                    null,
                    "LISTED",
                    "run",
                    "UNICREDIT",
                    "LU3059551591",
                    "Fund",
                    "https://k/a.pdf",
                    "42",
                    null,
                    null,
                    null,
                    NOW)));
  }

  @Test
  void should_mapScrapedWithRunAndTimeOfScrape_when_eventIsScraped() {
    ProductScrape scrape = new ProductScrape("run", ProductScrapeStatus.REFUSED, "no", "ex1", NOW);

    ProductStagingDocument document =
        mapper.toDocument(new ProductEvent.Scraped(Issuer.UNICREDIT, "LU3059551591", scrape));

    assertSoftly(softly ->
        softly
            .assertThat(document)
            .isEqualTo(
                new ProductStagingDocument(
                    null,
                    "SCRAPED",
                    "run",
                    "UNICREDIT",
                    "LU3059551591",
                    null,
                    null,
                    null,
                    "REFUSED",
                    "no",
                    "ex1",
                    NOW)));
  }

  @Test
  void should_mapListingCompleted_when_eventIsListingCompleted() {
    ProductStagingDocument document =
        mapper.toDocument(new ProductEvent.ListingCompleted(Issuer.UNICREDIT, "run", NOW));

    assertSoftly(softly -> {
      softly.assertThat(document.type()).isEqualTo("LISTING_COMPLETED");
      softly.assertThat(document.isin()).isNull();
      softly.assertThat(document.occurredAt()).isEqualTo(NOW);
    });
  }
}
