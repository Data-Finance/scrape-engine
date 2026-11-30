package it.datafinance.scrape_engine.application.port.out;

import it.datafinance.scrape_engine.domain.model.KidData;
import it.datafinance.scrape_engine.domain.model.TokenUsage;
import org.jspecify.annotations.Nullable;

public sealed interface KidExtractionResult {

  @Nullable String model();

  @Nullable String responseId();

  @Nullable TokenUsage usage();

  /** The model returned the data; {@code rawJson} is its unparsed answer. */
  record Extracted(
      KidData data,
      String rawJson,
      @Nullable String model,
      @Nullable String responseId,
      @Nullable TokenUsage usage)
      implements KidExtractionResult {}

  /** The model declined to answer. */
  record Refused(
      String refusal,
      @Nullable String model,
      @Nullable String responseId,
      @Nullable TokenUsage usage)
      implements KidExtractionResult {}
}
