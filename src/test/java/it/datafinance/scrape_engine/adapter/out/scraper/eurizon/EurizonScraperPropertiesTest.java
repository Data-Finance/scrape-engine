package it.datafinance.scrape_engine.adapter.out.scraper.eurizon;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class EurizonScraperPropertiesTest {

  private static final URI SITE_URL = URI.create("https://example.com/documents");

  @Test
  void should_reject_when_siteUrlIsMissing() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(
                () -> new EurizonScraperProperties(null, Duration.ofSeconds(2), 0, "agent"))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("scraper.eurizon.site-url"));
  }

  @Test
  void should_reject_when_maxKidsIsNegative() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(
                () -> new EurizonScraperProperties(SITE_URL, Duration.ofSeconds(2), -1, "agent"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("max-kids"));
  }

  @Test
  void should_reject_when_downloadDelayIsNegative() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(
                () -> new EurizonScraperProperties(SITE_URL, Duration.ofSeconds(-1), 0, "agent"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("download-delay"));
  }

  @Test
  void should_accept_when_valuesAreValid() {
    EurizonScraperProperties properties =
        new EurizonScraperProperties(SITE_URL, Duration.ZERO, 0, "agent");

    assertSoftly(softly -> softly.assertThat(properties.siteUrl()).isEqualTo(SITE_URL));
  }
}
