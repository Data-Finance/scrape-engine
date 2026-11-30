package it.datafinance.scrape_engine.domain.model;

import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

/**
 * The instructions and model settings used to extract the data of the KIDs of one issuer.
 *
 * @param version monotonic per issuer, a stored version is never edited
 * @param reasoningEffort when null the application-wide default applies
 * @param temperature between 0 and 2, when null the application-wide default applies
 * @param maxOutputTokens when null the application-wide default applies
 * @param maxPages how many pages of the PDF are sent to the model
 */
public record ExtractionPrompt(
    Issuer issuer,
    int version,
    String model,
    @Nullable String reasoningEffort,
    @Nullable BigDecimal temperature,
    @Nullable Integer maxOutputTokens,
    String systemPrompt,
    String userPrompt,
    int maxPages) {

  private static final BigDecimal MAX_TEMPERATURE = BigDecimal.valueOf(2);

  public ExtractionPrompt {
    if (issuer == null) {
      throw new IllegalArgumentException("issuer must not be null");
    }
    if (version < 1) {
      throw new IllegalArgumentException("version must be at least 1: " + version);
    }
    requireText(model, "model");
    requireText(systemPrompt, "systemPrompt");
    requireText(userPrompt, "userPrompt");
    if (maxPages < 1) {
      throw new IllegalArgumentException("maxPages must be at least 1: " + maxPages);
    }
    if (temperature != null
        && (temperature.signum() < 0 || temperature.compareTo(MAX_TEMPERATURE) > 0)) {
      throw new IllegalArgumentException("temperature must be between 0 and 2: " + temperature);
    }
    if (maxOutputTokens != null && maxOutputTokens < 1) {
      throw new IllegalArgumentException("maxOutputTokens must be at least 1: " + maxOutputTokens);
    }
  }

  private static void requireText(@Nullable String value, String name) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException(name + " must not be blank");
    }
  }
}
