package it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.config;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

class ExtractionPromptPropertiesTest {

  private static ExtractionPromptProperties bind(Map<String, String> values) {
    return new Binder(new MapConfigurationPropertySource(values))
        .bindOrCreate("kid-extraction.prompts", ExtractionPromptProperties.class);
  }

  @Test
  void should_useDefaults_when_nothingIsConfigured() {
    ExtractionPromptProperties properties = bind(Map.of());

    assertSoftly(
        softly -> softly.assertThat(properties.cacheTtl()).isEqualTo(Duration.ofMinutes(10)));
  }

  @Test
  void should_bindValues_when_configured() {
    ExtractionPromptProperties properties = bind(Map.of("kid-extraction.prompts.cache-ttl", "0"));

    assertSoftly(softly -> softly.assertThat(properties.cacheTtl()).isZero());
  }

  @Test
  void should_reject_when_ttlIsNegative() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> bind(Map.of("kid-extraction.prompts.cache-ttl", "-1s")))
            .hasRootCauseMessage("kid-extraction.prompts.cache-ttl must not be negative"));
  }
}
