package it.datafinance.scrape_engine.adapter.out.openai.config;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

class OpenAiPropertiesTest {

  private static OpenAiProperties bind(Map<String, String> values) {
    return new Binder(new MapConfigurationPropertySource(values))
        .bindOrCreate("openai", OpenAiProperties.class);
  }

  @Test
  void should_useDefaults_when_nothingIsConfigured() {
    OpenAiProperties properties = bind(Map.of());

    assertSoftly(softly -> {
      softly.assertThat(properties.apiKey()).isEmpty();
      softly.assertThat(properties.baseUrl()).hasToString("https://api.openai.com/v1");
      softly.assertThat(properties.model()).isEqualTo("gpt-6-luna");
      softly.assertThat(properties.maxOutputTokens()).isEqualTo(512);
      softly.assertThat(properties.maxPages()).isEqualTo(3);
      softly.assertThat(properties.temperature()).isNull();
    });
  }

  @Test
  void should_bindTemperatureToNull_when_propertyIsEmpty() {
    OpenAiProperties properties = bind(Map.of("openai.temperature", "", "openai.api-key", ""));

    assertSoftly(softly -> softly.assertThat(properties.temperature()).isNull());
  }

  @Test
  void should_bindTemperature_when_propertyIsSet() {
    OpenAiProperties properties = bind(Map.of("openai.temperature", "0"));

    assertSoftly(softly ->
        softly.assertThat(properties.temperature()).isEqualByComparingTo(BigDecimal.ZERO));
  }

  @Test
  void should_reject_when_maxPagesIsZero() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> bind(Map.of("openai.max-pages", "0")))
            .hasRootCauseMessage("openai.max-pages must be at least 1"));
  }

  @Test
  void should_reject_when_maxOutputTokensIsZero() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> bind(Map.of("openai.max-output-tokens", "0")))
            .hasRootCauseMessage("openai.max-output-tokens must be at least 1"));
  }

  @Test
  void should_maskApiKey_when_printed() {
    OpenAiProperties withKey = bind(Map.of("openai.api-key", "sk-secret-123"));
    OpenAiProperties withoutKey = bind(Map.of());

    assertSoftly(softly -> {
      softly.assertThat(withKey.toString()).contains("apiKey=****").doesNotContain("sk-secret-123");
      softly.assertThat(withoutKey.toString()).contains("apiKey=<not set>");
    });
  }
}
