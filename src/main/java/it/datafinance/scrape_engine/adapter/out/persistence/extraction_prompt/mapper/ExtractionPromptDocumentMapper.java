package it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.mapper;

import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.document.ExtractionPromptDocument;
import it.datafinance.scrape_engine.domain.model.ExtractionPrompt;
import it.datafinance.scrape_engine.domain.model.Issuer;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

@Component
public class ExtractionPromptDocumentMapper {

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
}
