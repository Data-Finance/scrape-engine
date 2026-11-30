package it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.mapper;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.document.ExtractionPromptDocument;
import it.datafinance.scrape_engine.domain.model.ExtractionPrompt;
import it.datafinance.scrape_engine.domain.model.Issuer;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ExtractionPromptDocumentMapperTest {

  private static final Instant CREATED = Instant.parse("2026-11-01T00:00:00Z");

  private final ExtractionPromptDocumentMapper mapper = new ExtractionPromptDocumentMapper();

  private static ExtractionPromptDocument document(String issuer, Double temperature) {
    return new ExtractionPromptDocument(
        "id-1",
        issuer,
        3,
        true,
        "gpt-6-luna",
        "none",
        temperature,
        512,
        "system",
        "user",
        3,
        "notes",
        CREATED,
        null);
  }

  @Test
  void should_mapAllFieldsToDomain_when_documentIsValid() {
    ExtractionPrompt prompt = mapper.toDomain(document("UNICREDIT", 0.2));

    assertSoftly(softly -> {
      softly.assertThat(prompt.issuer()).isEqualTo(Issuer.UNICREDIT);
      softly.assertThat(prompt.version()).isEqualTo(3);
      softly.assertThat(prompt.model()).isEqualTo("gpt-6-luna");
      softly.assertThat(prompt.reasoningEffort()).isEqualTo("none");
      softly.assertThat(prompt.temperature()).isEqualTo(new BigDecimal("0.2"));
      softly.assertThat(prompt.maxOutputTokens()).isEqualTo(512);
      softly.assertThat(prompt.systemPrompt()).isEqualTo("system");
      softly.assertThat(prompt.userPrompt()).isEqualTo("user");
      softly.assertThat(prompt.maxPages()).isEqualTo(3);
    });
  }

  @Test
  void should_mapNullTemperature_when_documentHasNone() {
    ExtractionPrompt prompt = mapper.toDomain(document("EURIZON", null));

    assertSoftly(softly -> softly.assertThat(prompt.temperature()).isNull());
  }

  @Test
  void should_throw_when_issuerIsUnknown() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> mapper.toDomain(document("ACME", 0.0)))
            .isInstanceOf(IllegalArgumentException.class));
  }

  @Test
  void should_buildActiveSeedDocument_when_mappingToDocument() {
    ExtractionPrompt prompt =
        new ExtractionPrompt(
            Issuer.EURIZON, 1, "gpt-6-luna", "none", BigDecimal.ZERO, 512, "system", "user", 3);

    ExtractionPromptDocument document = mapper.toSeedDocument(prompt, CREATED);

    assertSoftly(softly -> {
      softly.assertThat(document.id()).isNull();
      softly.assertThat(document.issuer()).isEqualTo("EURIZON");
      softly.assertThat(document.version()).isEqualTo(1);
      softly.assertThat(document.active()).isTrue();
      softly.assertThat(document.model()).isEqualTo("gpt-6-luna");
      softly.assertThat(document.reasoningEffort()).isEqualTo("none");
      softly.assertThat(document.temperature()).isEqualTo(0.0);
      softly.assertThat(document.maxOutputTokens()).isEqualTo(512);
      softly.assertThat(document.systemPrompt()).isEqualTo("system");
      softly.assertThat(document.userPrompt()).isEqualTo("user");
      softly.assertThat(document.maxPages()).isEqualTo(3);
      softly.assertThat(document.notes()).isEqualTo("Seeded from the bundled default prompt");
      softly.assertThat(document.createdAt()).isEqualTo(CREATED);
      softly.assertThat(document.updatedAt()).isNull();
    });
  }
}
