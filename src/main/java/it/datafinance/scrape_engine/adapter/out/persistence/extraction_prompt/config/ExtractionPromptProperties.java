package it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings of the extraction prompts.
 *
 * @param cacheTtl how long a prompt read from Mongo is reused, zero to read it every time
 * @param seedOnStartup insert the bundled default prompt of every issuer that has none
 */
@ConfigurationProperties(prefix = "kid-extraction.prompts")
public record ExtractionPromptProperties(
    @DefaultValue("10m") Duration cacheTtl, @DefaultValue("true") boolean seedOnStartup) {

  public ExtractionPromptProperties {
    if (cacheTtl.isNegative()) {
      throw new IllegalArgumentException("kid-extraction.prompts.cache-ttl must not be negative");
    }
  }
}
