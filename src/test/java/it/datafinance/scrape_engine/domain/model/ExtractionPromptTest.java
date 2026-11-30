package it.datafinance.scrape_engine.domain.model;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class ExtractionPromptTest {

  private static ExtractionPrompt prompt(
      @Nullable Issuer issuer,
      int version,
      String model,
      @Nullable BigDecimal temperature,
      @Nullable Integer maxOutputTokens,
      String systemPrompt,
      String userPrompt,
      int maxPages) {
    return new ExtractionPrompt(
        issuer,
        version,
        model,
        "none",
        temperature,
        maxOutputTokens,
        systemPrompt,
        userPrompt,
        maxPages);
  }

  private static ExtractionPrompt valid() {
    return prompt(Issuer.EURIZON, 1, "gpt-6-luna", BigDecimal.ZERO, 512, "system", "user", 3);
  }

  @Test
  void should_create_when_valuesAreValid() {
    ExtractionPrompt prompt = valid();

    assertSoftly(softly -> {
      softly.assertThat(prompt.issuer()).isEqualTo(Issuer.EURIZON);
      softly.assertThat(prompt.version()).isEqualTo(1);
      softly.assertThat(prompt.maxPages()).isEqualTo(3);
    });
  }

  @Test
  void should_create_when_optionalSettingsAreNull() {
    ExtractionPrompt prompt = prompt(Issuer.EURIZON, 1, "m", null, null, "s", "u", 1);

    assertSoftly(softly -> {
      softly.assertThat(prompt.temperature()).isNull();
      softly.assertThat(prompt.maxOutputTokens()).isNull();
    });
  }

  @Test
  void should_create_when_temperatureIsOnTheBounds() {
    assertSoftly(softly -> {
      softly
          .assertThat(prompt(Issuer.EURIZON, 1, "m", BigDecimal.ZERO, null, "s", "u", 1))
          .isNotNull();
      softly
          .assertThat(prompt(Issuer.EURIZON, 1, "m", new BigDecimal("2.0"), null, "s", "u", 1))
          .isNotNull();
    });
  }

  @Test
  void should_reject_when_issuerIsNull() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> prompt(null, 1, "m", null, null, "s", "u", 1))
            .isInstanceOf(IllegalArgumentException.class));
  }

  @Test
  void should_reject_when_versionIsLessThanOne() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> prompt(Issuer.EURIZON, 0, "m", null, null, "s", "u", 1))
            .isInstanceOf(IllegalArgumentException.class));
  }

  @Test
  void should_reject_when_modelIsBlank() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> prompt(Issuer.EURIZON, 1, " ", null, null, "s", "u", 1))
            .isInstanceOf(IllegalArgumentException.class));
  }

  @Test
  void should_reject_when_systemPromptIsBlank() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> prompt(Issuer.EURIZON, 1, "m", null, null, "", "u", 1))
            .isInstanceOf(IllegalArgumentException.class));
  }

  @Test
  void should_reject_when_userPromptIsBlank() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> prompt(Issuer.EURIZON, 1, "m", null, null, "s", " ", 1))
            .isInstanceOf(IllegalArgumentException.class));
  }

  @Test
  void should_reject_when_maxPagesIsLessThanOne() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> prompt(Issuer.EURIZON, 1, "m", null, null, "s", "u", 0))
            .isInstanceOf(IllegalArgumentException.class));
  }

  @Test
  void should_reject_when_temperatureIsOutOfRange() {
    assertSoftly(softly -> {
      softly
          .assertThatThrownBy(
              () -> prompt(Issuer.EURIZON, 1, "m", new BigDecimal("-0.1"), null, "s", "u", 1))
          .isInstanceOf(IllegalArgumentException.class);
      softly
          .assertThatThrownBy(
              () -> prompt(Issuer.EURIZON, 1, "m", new BigDecimal("2.1"), null, "s", "u", 1))
          .isInstanceOf(IllegalArgumentException.class);
    });
  }

  @Test
  void should_reject_when_maxOutputTokensIsLessThanOne() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> prompt(Issuer.EURIZON, 1, "m", null, 0, "s", "u", 1))
            .isInstanceOf(IllegalArgumentException.class));
  }
}
