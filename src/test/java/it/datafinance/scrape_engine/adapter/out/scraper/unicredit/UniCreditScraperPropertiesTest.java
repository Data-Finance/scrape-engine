package it.datafinance.scrape_engine.adapter.out.scraper.unicredit;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class UniCreditScraperPropertiesTest {

  private static final String KID_TEMPLATE = "https://docs.example.com/KID_{isin}.pdf";
  private static final String DOWNLOADS_TEMPLATE =
      "https://example.com/downloads.json?productId={productId}";

  private static UniCreditScraperProperties properties(
      String kidTemplate, String downloadsTemplate, int maxKids) {
    return new UniCreditScraperProperties(
        URI.create("https://example.com/list"),
        kidTemplate,
        downloadsTemplate,
        "https://example.com/",
        Duration.ofSeconds(2),
        maxKids,
        "agent");
  }

  @Test
  void should_buildKidAndDownloadsUrls_when_templatesHavePlaceholders() {
    UniCreditScraperProperties properties = properties(KID_TEMPLATE, DOWNLOADS_TEMPLATE, 0);

    assertSoftly(softly -> {
      softly
          .assertThat(properties.kidUrl("LU3059551591"))
          .isEqualTo(URI.create("https://docs.example.com/KID_LU3059551591.pdf"));
      softly
          .assertThat(properties.downloadsUrl("499045702"))
          .isEqualTo(URI.create("https://example.com/downloads.json?productId=499045702"));
    });
  }

  @Test
  void should_reject_when_templatesLackPlaceholderOrValuesAreInvalid() {
    assertSoftly(softly -> {
      softly
          .assertThatThrownBy(
              () -> properties("https://docs.example.com/KID.pdf", DOWNLOADS_TEMPLATE, 0))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("{isin}");
      softly
          .assertThatThrownBy(
              () -> properties(KID_TEMPLATE, "https://example.com/downloads.json", 0))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("{productId}");
      softly
          .assertThatThrownBy(() -> properties(KID_TEMPLATE, DOWNLOADS_TEMPLATE, -1))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("max-kids");
    });
  }

  @Test
  void should_reject_when_listUrlIsMissingOrDelayIsNegative() {
    assertSoftly(softly -> {
      softly
          .assertThatThrownBy(() ->
              new UniCreditScraperProperties(
                  null,
                  KID_TEMPLATE,
                  DOWNLOADS_TEMPLATE,
                  "https://example.com/",
                  Duration.ofSeconds(2),
                  0,
                  "agent"))
          .isInstanceOf(NullPointerException.class)
          .hasMessageContaining("scraper.unicredit.list-url");
      softly
          .assertThatThrownBy(() ->
              new UniCreditScraperProperties(
                  URI.create("https://example.com/list"),
                  KID_TEMPLATE,
                  DOWNLOADS_TEMPLATE,
                  "https://example.com/",
                  Duration.ofSeconds(-1),
                  0,
                  "agent"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("download-delay");
    });
  }
}
