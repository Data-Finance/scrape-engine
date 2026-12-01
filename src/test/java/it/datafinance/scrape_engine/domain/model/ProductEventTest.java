package it.datafinance.scrape_engine.domain.model;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.net.URI;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ProductEventTest {

  private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");

  @Test
  void should_exposeIssuerOfProduct_when_eventIsListed() {
    Product product =
        new Product(Issuer.UNICREDIT, "LU3059551591", "Fund", URI.create("https://k"), null);

    ProductEvent event = new ProductEvent.Listed(product, "run", NOW);

    assertSoftly(softly -> {
      softly.assertThat(event.issuer()).isEqualTo(Issuer.UNICREDIT);
      softly.assertThat(event.runId()).isEqualTo("run");
      softly.assertThat(event.occurredAt()).isEqualTo(NOW);
    });
  }

  @Test
  void should_exposeRunIdAndTimeOfScrape_when_eventIsScraped() {
    ProductScrape scrape = new ProductScrape("run", ProductScrapeStatus.SUCCESS, null, null, NOW);

    ProductEvent event = new ProductEvent.Scraped(Issuer.UNICREDIT, "LU3059551591", scrape);

    assertSoftly(softly -> {
      softly.assertThat(event.runId()).isEqualTo("run");
      softly.assertThat(event.occurredAt()).isEqualTo(NOW);
    });
  }

  @Test
  void should_reject_when_scrapedIsinIsInvalid() {
    ProductScrape scrape = new ProductScrape("run", ProductScrapeStatus.SUCCESS, null, null, NOW);

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> new ProductEvent.Scraped(Issuer.UNICREDIT, "bad", scrape))
            .isInstanceOf(IllegalArgumentException.class));
  }
}
