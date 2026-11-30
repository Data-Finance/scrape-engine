package it.datafinance.scrape_engine.adapter.out.openai.config;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings of the OpenAI Responses API client. The model, reasoning effort and temperature come
 * from the extraction prompt of the issuer; only the maximum output tokens it leaves empty fall
 * back to the value given here.
 */
@ConfigurationProperties(prefix = "openai")
public record OpenAiProperties(
    @DefaultValue("") String apiKey,
    @DefaultValue("https://api.openai.com/v1") URI baseUrl,
    @DefaultValue("512") int maxOutputTokens) {

  /** Same as the default record string, but the API key is masked. */
  @Override
  public String toString() {
    return "OpenAiProperties[apiKey="
        + (apiKey.isBlank() ? "<not set>" : "****")
        + ", baseUrl="
        + baseUrl
        + ", maxOutputTokens="
        + maxOutputTokens
        + "]";
  }

  public OpenAiProperties {
    if (maxOutputTokens < 1) {
      throw new IllegalArgumentException("openai.max-output-tokens must be at least 1");
    }
  }

  /** The Responses API endpoint, whether or not the base URL ends with a slash. */
  public URI responsesUri() {
    String base = baseUrl.toString();
    return URI.create(
        (base.endsWith("/") ? base.substring(0, base.length() - 1) : base) + "/responses");
  }
}
