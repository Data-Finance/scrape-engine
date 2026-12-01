package it.datafinance.scrape_engine.adapter.out.scrape_queue.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings of the queue of sync and scrape runs.
 *
 * @param capacity how many runs may wait, besides the one running
 * @param stopTimeout how long shutdown waits for the running run after interrupting it
 */
@ConfigurationProperties(prefix = "scrape.queue")
public record ScrapeQueueProperties(
    @DefaultValue("20") int capacity, @DefaultValue("10s") Duration stopTimeout) {

  public ScrapeQueueProperties {
    if (capacity < 1) {
      throw new IllegalArgumentException("scrape.queue.capacity must be at least 1");
    }
    if (stopTimeout.isNegative()) {
      throw new IllegalArgumentException("scrape.queue.stop-timeout must not be negative");
    }
  }
}
