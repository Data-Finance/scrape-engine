package it.datafinance.scrape_engine.adapter.out.scraper.eurizon;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings of the Eurizon scraper.
 *
 * @param siteUrl the documentation page that lists the KIDs
 * @param downloadDelay minimum interval between two requests: the site blocks faster clients
 * @param maxKids maximum number of KIDs per run, 0 for all of them
 */
@ConfigurationProperties(prefix = "scraper.eurizon")
public record EurizonScraperProperties(
    URI siteUrl,
    @DefaultValue("2s") Duration downloadDelay,
    @DefaultValue("0") int maxKids,
    String userAgent) {

  public EurizonScraperProperties {
    Objects.requireNonNull(siteUrl, "scraper.eurizon.site-url is required");
    if (maxKids < 0) {
      throw new IllegalArgumentException("scraper.eurizon.max-kids must not be negative");
    }
    if (downloadDelay.isNegative()) {
      throw new IllegalArgumentException("scraper.eurizon.download-delay must not be negative");
    }
  }
}
