package it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import it.datafinance.scrape_engine.domain.model.ExtractionPrompt;
import it.datafinance.scrape_engine.domain.model.Issuer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class DefaultExtractionPromptsTest {

  private final DefaultExtractionPrompts defaults = new DefaultExtractionPrompts();

  @ParameterizedTest
  @EnumSource(Issuer.class)
  void should_returnValidVersionOne_when_askedForAnIssuer(Issuer issuer) {
    ExtractionPrompt prompt = defaults.forIssuer(issuer);

    assertSoftly(softly -> {
      softly.assertThat(prompt.issuer()).isEqualTo(issuer);
      softly.assertThat(prompt.version()).isEqualTo(1);
      softly.assertThat(prompt.model()).isEqualTo("gpt-6-luna");
      softly.assertThat(prompt.maxPages()).isEqualTo(3);
    });
  }

  @Test
  void should_mentionEurizonLabel_when_eurizonPrompt() {
    ExtractionPrompt prompt = defaults.forIssuer(Issuer.EURIZON);

    assertSoftly(softly -> softly.assertThat(prompt.systemPrompt()).contains("Data validità KID"));
  }

  @Test
  void should_mentionUniCreditLabel_when_uniCreditPrompt() {
    ExtractionPrompt prompt = defaults.forIssuer(Issuer.UNICREDIT);

    assertSoftly(softly ->
        softly.assertThat(prompt.systemPrompt()).contains("La data del presente documento"));
  }
}
