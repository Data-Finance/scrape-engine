package it.datafinance.scrape_engine.adapter.out.openai.config;

import java.math.BigDecimal;
import java.net.URI;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings of the OpenAI Responses API client.
 *
 * @param reasoningEffort omitted from the request when null or blank
 * @param temperature omitted from the request when null
 */
@ConfigurationProperties(prefix = "openai")
public record OpenAiProperties(
    @DefaultValue("") String apiKey,
    @DefaultValue("https://api.openai.com/v1") URI baseUrl,
    @DefaultValue("gpt-6-luna") String model,
    @Nullable String reasoningEffort,
    @Nullable BigDecimal temperature,
    @DefaultValue("512") int maxOutputTokens,
    @DefaultValue("3") int maxPages) {

  /** Same as the default record string, but the API key is masked. */
  @Override
  public String toString() {
    return "OpenAiProperties[apiKey="
        + (apiKey.isBlank() ? "<not set>" : "****")
        + ", baseUrl="
        + baseUrl
        + ", model="
        + model
        + ", reasoningEffort="
        + reasoningEffort
        + ", temperature="
        + temperature
        + ", maxOutputTokens="
        + maxOutputTokens
        + ", maxPages="
        + maxPages
        + "]";
  }

  public OpenAiProperties {
    if (maxOutputTokens < 1) {
      throw new IllegalArgumentException("openai.max-output-tokens must be at least 1");
    }
    if (maxPages < 1) {
      throw new IllegalArgumentException("openai.max-pages must be at least 1");
    }
  }
}
