package it.datafinance.scrape_engine.adapter.in.change_stream.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings of the change stream on the product staging collection.
 *
 * @param retryDelay wait before reopening the stream after a failure
 * @param maxAwaitTime how long the server holds a read when there is nothing new, which is also how
 *     quickly a stop is noticed
 * @param idleTokenSaveInterval how often the resume token is saved while no event arrives, so a
 *     quiet collection never makes the saved token fall out of the oplog
 * @param stopTimeout how long a stop waits for the watcher thread
 */
@ConfigurationProperties(prefix = "products.change-stream")
public record ProductStagingWatcherProperties(
    @DefaultValue("5s") Duration retryDelay,
    @DefaultValue("1s") Duration maxAwaitTime,
    @DefaultValue("1m") Duration idleTokenSaveInterval,
    @DefaultValue("10s") Duration stopTimeout) {

  private static final String PREFIX = "products.change-stream.";

  public ProductStagingWatcherProperties {
    requirePositive(retryDelay, "retry-delay");
    requirePositive(maxAwaitTime, "max-await-time");
    requirePositive(idleTokenSaveInterval, "idle-token-save-interval");
    requirePositive(stopTimeout, "stop-timeout");
  }

  private static void requirePositive(Duration value, String name) {
    if (value.isNegative() || value.isZero()) {
      throw new IllegalArgumentException(PREFIX + name + " must be positive");
    }
  }
}
