package it.datafinance.scrape_engine.application.exception;

import it.datafinance.scrape_engine.domain.model.TokenUsage;
import org.jspecify.annotations.Nullable;

/**
 * The data of a KID could not be extracted. Carries whatever the provider reported about the call.
 */
public class KidExtractionException extends RuntimeException {

  private final @Nullable String responseId;
  private final @Nullable String model;
  private final @Nullable TokenUsage usage;

  public KidExtractionException(String message) {
    this(message, null, null, null);
  }

  public KidExtractionException(String message, Throwable cause) {
    super(message, cause);
    this.responseId = null;
    this.model = null;
    this.usage = null;
  }

  public KidExtractionException(
      String message,
      Throwable cause,
      @Nullable String responseId,
      @Nullable String model,
      @Nullable TokenUsage usage) {
    super(message, cause);
    this.responseId = responseId;
    this.model = model;
    this.usage = usage;
  }

  public KidExtractionException(
      String message,
      @Nullable String responseId,
      @Nullable String model,
      @Nullable TokenUsage usage) {
    super(message);
    this.responseId = responseId;
    this.model = model;
    this.usage = usage;
  }

  public @Nullable String responseId() {
    return responseId;
  }

  public @Nullable String model() {
    return model;
  }

  public @Nullable TokenUsage usage() {
    return usage;
  }
}
