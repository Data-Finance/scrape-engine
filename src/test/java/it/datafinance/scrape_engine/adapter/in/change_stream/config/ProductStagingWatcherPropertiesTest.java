package it.datafinance.scrape_engine.adapter.in.change_stream.config;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class ProductStagingWatcherPropertiesTest {

  @Test
  void should_reject_when_durationIsNotPositive() {
    Duration ok = Duration.ofSeconds(1);
    assertSoftly(softly -> {
      softly
          .assertThatThrownBy(() -> new ProductStagingWatcherProperties(Duration.ZERO, ok, ok, ok))
          .hasMessageContaining("retry-delay");
      softly
          .assertThatThrownBy(
              () -> new ProductStagingWatcherProperties(ok, ok, Duration.ofSeconds(-1), ok))
          .hasMessageContaining("idle-token-save-interval");
    });
  }
}
