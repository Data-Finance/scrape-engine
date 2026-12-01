package it.datafinance.scrape_engine.domain.model;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * The outcome of scraping one product: a failed status always comes with an error message.
 *
 * @param runId the scrape run that produced it
 * @param extractionId the stored KID extraction, when there is one
 */
public record ProductScrape(
    String runId,
    ProductScrapeStatus status,
    @Nullable String errorMessage,
    @Nullable String extractionId,
    Instant scrapedAt) {

  public ProductScrape {
    if (runId == null || runId.isBlank()) {
      throw new IllegalArgumentException("runId must not be blank");
    }
    if (status == null || scrapedAt == null) {
      throw new IllegalArgumentException("status and scrapedAt must not be null");
    }
    if (status == ProductScrapeStatus.SUCCESS) {
      if (errorMessage != null) {
        throw new IllegalArgumentException("a SUCCESS scrape has no errorMessage");
      }
    } else if (errorMessage == null || errorMessage.isBlank()) {
      throw new IllegalArgumentException("a " + status + " scrape needs an errorMessage");
    }
  }
}
