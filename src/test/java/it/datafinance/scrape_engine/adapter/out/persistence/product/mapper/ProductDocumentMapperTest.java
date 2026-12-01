package it.datafinance.scrape_engine.adapter.out.persistence.product.mapper;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import it.datafinance.scrape_engine.adapter.out.persistence.product.document.LastScrapeDocument;
import it.datafinance.scrape_engine.adapter.out.persistence.product.document.ProductDocument;
import it.datafinance.scrape_engine.domain.model.CatalogProduct;
import it.datafinance.scrape_engine.domain.model.ProductScrapeStatus;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ProductDocumentMapperTest {

  private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");

  private final ProductDocumentMapper mapper = new ProductDocumentMapper();

  private static ProductDocument document(LastScrapeDocument lastScrape) {
    return new ProductDocument(
        "id1",
        "UNICREDIT",
        "LU3059551591",
        "Fund",
        "https://k/a.pdf",
        "42",
        true,
        NOW,
        NOW,
        "run0",
        lastScrape,
        NOW);
  }

  @Test
  void should_mapAllFields_when_lastScrapeIsPresent() {
    CatalogProduct product =
        mapper.toDomain(document(new LastScrapeDocument("REFUSED", "no", "ex1", "run1", NOW)));

    assertSoftly(softly -> {
      softly.assertThat(product.product().sourceId()).isEqualTo("42");
      softly.assertThat(product.product().kidUrl().toString()).isEqualTo("https://k/a.pdf");
      softly.assertThat(product.active()).isTrue();
      softly.assertThat(product.lastListedRunId()).isEqualTo("run0");
      softly.assertThat(product.lastScrape().status()).isEqualTo(ProductScrapeStatus.REFUSED);
      softly.assertThat(product.lastScrape().errorMessage()).isEqualTo("no");
      softly.assertThat(product.lastScrape().extractionId()).isEqualTo("ex1");
    });
  }

  @Test
  void should_mapNullLastScrape_when_neverScraped() {
    CatalogProduct product = mapper.toDomain(document(null));

    assertSoftly(softly -> softly.assertThat(product.lastScrape()).isNull());
  }
}
