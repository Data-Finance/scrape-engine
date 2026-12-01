package it.datafinance.scrape_engine.domain.model;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ProductScrapeTest {

  private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");

  @Test
  void should_reject_when_successHasErrorMessage() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(
                () -> new ProductScrape("run", ProductScrapeStatus.SUCCESS, "oops", "x", NOW))
            .isInstanceOf(IllegalArgumentException.class));
  }

  @ParameterizedTest
  @EnumSource(value = ProductScrapeStatus.class, names = "SUCCESS", mode = EnumSource.Mode.EXCLUDE)
  void should_reject_when_failureHasNoErrorMessage(ProductScrapeStatus status) {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> new ProductScrape("run", status, null, null, NOW))
            .isInstanceOf(IllegalArgumentException.class));
  }

  @Test
  void should_reject_when_runIdIsBlank() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(
                () -> new ProductScrape(" ", ProductScrapeStatus.SUCCESS, null, null, NOW))
            .isInstanceOf(IllegalArgumentException.class));
  }

  @Test
  void should_create_when_successHasNoErrorMessage() {
    ProductScrape scrape = new ProductScrape("run", ProductScrapeStatus.SUCCESS, null, "e1", NOW);

    assertSoftly(softly -> softly.assertThat(scrape.extractionId()).isEqualTo("e1"));
  }
}
