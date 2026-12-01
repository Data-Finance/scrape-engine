package it.datafinance.scrape_engine.application.port.in;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What became of a scrape request.
 *
 * @param runId the queued run, {@code null} when no ISIN was accepted
 * @param accepted the normalized ISINs that will be scraped
 */
public record ScrapeSubmission(
    @Nullable String runId, List<String> accepted, List<RejectedProduct> rejected) {

  public ScrapeSubmission {
    accepted = List.copyOf(accepted);
    rejected = List.copyOf(rejected);
  }
}
