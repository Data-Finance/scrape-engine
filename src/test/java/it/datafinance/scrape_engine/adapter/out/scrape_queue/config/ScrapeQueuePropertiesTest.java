package it.datafinance.scrape_engine.adapter.out.scrape_queue.config;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class ScrapeQueuePropertiesTest {

  @Test
  void should_reject_when_capacityIsBelowOne() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> new ScrapeQueueProperties(0, Duration.ofSeconds(1)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("capacity"));
  }
}
