package it.datafinance.scrape_engine.domain.model;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * The outcome of extracting the data of one scraped KID. Exactly one of {@code data}, {@code
 * refusal} and {@code errorMessage} is set, according to {@code status}.
 *
 * @param id persistence identifier, {@code null} until the extraction has been stored
 * @param promptVersion version of the {@link ExtractionPrompt} used, null if none could be loaded
 * @param scrapedIsin the ISIN found while scraping, which may differ from {@code data.isin()}
 */
public record KidExtraction(
    @Nullable String id,
    Issuer issuer,
    String fileName,
    String productName,
    String scrapedIsin,
    KidExtractionStatus status,
    @Nullable KidData data,
    @Nullable String refusal,
    @Nullable String errorMessage,
    @Nullable Integer promptVersion,
    @Nullable String model,
    @Nullable String responseId,
    @Nullable TokenUsage usage,
    Instant extractedAt) {

  public KidExtraction {
    if (issuer == null) {
      throw new IllegalArgumentException("issuer must not be null");
    }
    if (status == null) {
      throw new IllegalArgumentException("status must not be null");
    }
    switch (status) {
      case SUCCESS -> {
        if (data == null) {
          throw new IllegalArgumentException("a SUCCESS extraction needs data");
        }
      }
      case REFUSED -> {
        if (refusal == null) {
          throw new IllegalArgumentException("a REFUSED extraction needs a refusal");
        }
      }
      case FAILED -> {
        if (errorMessage == null) {
          throw new IllegalArgumentException("a FAILED extraction needs an errorMessage");
        }
      }
    }
  }
}
