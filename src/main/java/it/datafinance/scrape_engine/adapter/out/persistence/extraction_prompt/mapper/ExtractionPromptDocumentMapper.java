package it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.mapper;

import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.document.ExtractionPromptDocument;
import it.datafinance.scrape_engine.domain.model.ExtractionPrompt;
import it.datafinance.scrape_engine.domain.model.Issuer;
import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class ExtractionPromptDocumentMapper {

  private static final String SEED_NOTES = "Seeded from the bundled default prompt";

  /**
   * @throws IllegalArgumentException if the document holds an unknown issuer or breaks the rules of
   *     {@link ExtractionPrompt}
   */
  public ExtractionPrompt toDomain(ExtractionPromptDocument document) {
    Double temperature = document.temperature();
    return new ExtractionPrompt(
        Issuer.valueOf(document.issuer()),
        document.version(),
        document.model(),
        document.reasoningEffort(),
        temperature == null ? null : BigDecimal.valueOf(temperature),
        document.maxOutputTokens(),
        document.systemPrompt(),
        document.userPrompt(),
        document.maxPages());
  }

  /** The document that stores a bundled default as the active prompt of its issuer. */
  public ExtractionPromptDocument toSeedDocument(ExtractionPrompt prompt, Instant createdAt) {
    BigDecimal temperature = prompt.temperature();
    return new ExtractionPromptDocument(
        null,
        prompt.issuer().name(),
        prompt.version(),
        true,
        prompt.model(),
        prompt.reasoningEffort(),
        temperature == null ? null : temperature.doubleValue(),
        prompt.maxOutputTokens(),
        prompt.systemPrompt(),
        prompt.userPrompt(),
        prompt.maxPages(),
        SEED_NOTES,
        createdAt,
        null);
  }
}
