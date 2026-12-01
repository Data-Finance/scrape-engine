package it.datafinance.scrape_engine.adapter.in.change_stream.mapper;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.Product;
import it.datafinance.scrape_engine.domain.model.ProductEvent;
import it.datafinance.scrape_engine.domain.model.ProductScrape;
import it.datafinance.scrape_engine.domain.model.ProductScrapeStatus;
import java.net.URI;
import java.time.Instant;
import java.util.Date;
import org.bson.Document;
import org.junit.jupiter.api.Test;

class ProductStagingEventMapperTest {

  private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");

  private final ProductStagingEventMapper mapper = new ProductStagingEventMapper();

  private static Document base(String type) {
    return new Document("type", type)
        .append("runId", "run")
        .append("issuer", "UNICREDIT")
        .append("occurredAt", Date.from(NOW));
  }

  @Test
  void should_decodeListed_when_typeIsListed() {
    Document document =
        base("LISTED")
            .append("isin", "LU3059551591")
            .append("name", "Fund")
            .append("kidUrl", "https://k/a.pdf")
            .append("sourceId", "42");

    assertSoftly(softly ->
        softly
            .assertThat(mapper.toEvent(document))
            .isEqualTo(
                new ProductEvent.Listed(
                    new Product(
                        Issuer.UNICREDIT,
                        "LU3059551591",
                        "Fund",
                        URI.create("https://k/a.pdf"),
                        "42"),
                    "run",
                    NOW)));
  }

  @Test
  void should_decodeNullSourceId_when_absent() {
    Document document =
        base("LISTED")
            .append("isin", "LU3059551591")
            .append("name", "Fund")
            .append("kidUrl", "https://k/a.pdf");

    ProductEvent.Listed event = (ProductEvent.Listed) mapper.toEvent(document);

    assertSoftly(softly -> softly.assertThat(event.product().sourceId()).isNull());
  }

  @Test
  void should_decodeScraped_when_typeIsScraped() {
    Document document =
        base("SCRAPED")
            .append("isin", "LU3059551591")
            .append("status", "EXTRACTION_FAILED")
            .append("errorMessage", "boom")
            .append("extractionId", "ex1");

    assertSoftly(softly ->
        softly
            .assertThat(mapper.toEvent(document))
            .isEqualTo(
                new ProductEvent.Scraped(
                    Issuer.UNICREDIT,
                    "LU3059551591",
                    new ProductScrape(
                        "run", ProductScrapeStatus.EXTRACTION_FAILED, "boom", "ex1", NOW))));
  }

  @Test
  void should_decodeListingCompleted_when_typeIsListingCompleted() {
    assertSoftly(softly ->
        softly
            .assertThat(mapper.toEvent(base("LISTING_COMPLETED")))
            .isEqualTo(new ProductEvent.ListingCompleted(Issuer.UNICREDIT, "run", NOW)));
  }

  @Test
  void should_reject_when_typeIsUnknown() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> mapper.toEvent(base("WHATEVER")))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("unknown type"));
  }

  @Test
  void should_reject_when_requiredFieldIsMissing() {
    Document document = base("LISTED").append("isin", "LU3059551591");

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> mapper.toEvent(document))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("name"));
  }
}
