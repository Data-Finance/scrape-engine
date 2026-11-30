package it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt;

import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.document.ExtractionPromptDocument;
import it.datafinance.scrape_engine.domain.model.Issuer;
import java.time.Instant;

final class ExtractionPromptTestSupport {

  private ExtractionPromptTestSupport() {}

  static ExtractionPromptDocument document(Issuer issuer, int version) {
    return new ExtractionPromptDocument(
        "id-" + issuer + "-" + version,
        issuer.name(),
        version,
        true,
        "gpt-mongo",
        "low",
        0.5,
        700,
        "system from mongo " + issuer,
        "user from mongo " + issuer,
        2,
        "notes",
        Instant.parse("2026-11-01T00:00:00Z"),
        null);
  }
}
