package it.datafinance.scrape_engine.adapter.out.scraper.unicredit;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings of the UniCredit scraper.
 *
 * @param listUrl the quick search endpoint, which lists every fund
 * @param kidUrlTemplate where the KID of a fund is, with an {@code {isin}} placeholder
 * @param downloadsUrlTemplate the downloads of a product, with a {@code {productId}} placeholder
 * @param referer sent with every request, the site refuses requests without it
 * @param downloadDelay minimum interval between two requests
 * @param maxKids maximum number of KIDs per run, 0 for all of them
 */
@ConfigurationProperties(prefix = "scraper.unicredit")
public record UniCreditScraperProperties(
    URI listUrl,
    String kidUrlTemplate,
    String downloadsUrlTemplate,
    String referer,
    @DefaultValue("2s") Duration downloadDelay,
    @DefaultValue("0") int maxKids,
    String userAgent) {

  private static final String ISIN_PLACEHOLDER = "{isin}";
  private static final String PRODUCT_ID_PLACEHOLDER = "{productId}";

  public UniCreditScraperProperties {
    Objects.requireNonNull(listUrl, "scraper.unicredit.list-url is required");
    if (!kidUrlTemplate.contains(ISIN_PLACEHOLDER)) {
      throw new IllegalArgumentException(
          "scraper.unicredit.kid-url-template must contain " + ISIN_PLACEHOLDER);
    }
    if (!downloadsUrlTemplate.contains(PRODUCT_ID_PLACEHOLDER)) {
      throw new IllegalArgumentException(
          "scraper.unicredit.downloads-url-template must contain " + PRODUCT_ID_PLACEHOLDER);
    }
    if (maxKids < 0) {
      throw new IllegalArgumentException("scraper.unicredit.max-kids must not be negative");
    }
    if (downloadDelay.isNegative()) {
      throw new IllegalArgumentException("scraper.unicredit.download-delay must not be negative");
    }
  }

  URI kidUrl(String isin) {
    return URI.create(kidUrlTemplate.replace(ISIN_PLACEHOLDER, isin));
  }

  URI downloadsUrl(String productId) {
    return URI.create(downloadsUrlTemplate.replace(PRODUCT_ID_PLACEHOLDER, productId));
  }
}
