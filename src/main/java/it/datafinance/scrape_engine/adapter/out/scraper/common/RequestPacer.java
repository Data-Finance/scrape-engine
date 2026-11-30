package it.datafinance.scrape_engine.adapter.out.scraper.common;

import java.time.Duration;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.LongSupplier;

/**
 * Spaces the requests to a site: at least the minimum interval passes between the end of a request
 * and the start of the next one. Requests are also serialized: {@link #awaitTurn()} holds the turn
 * until {@link #release()}, so callers must pair them, normally with try/finally.
 */
class RequestPacer {

  @FunctionalInterface
  interface Sleeper {
    void sleep(Duration duration) throws InterruptedException;
  }

  private final Duration minInterval;
  private final LongSupplier nanoTime;
  private final Sleeper sleeper;
  private final ReentrantLock turn = new ReentrantLock();
  private boolean released;
  private long lastReleaseNanos;

  RequestPacer(Duration minInterval) {
    this(minInterval, System::nanoTime, Thread::sleep);
  }

  RequestPacer(Duration minInterval, LongSupplier nanoTime, Sleeper sleeper) {
    this.minInterval = minInterval;
    this.nanoTime = nanoTime;
    this.sleeper = sleeper;
  }

  /** Takes the turn, waiting for what is left of the interval since the last request ended. */
  void awaitTurn() throws InterruptedException {
    turn.lockInterruptibly();
    try {
      if (!released) {
        return;
      }
      Duration remaining =
          minInterval.minus(Duration.ofNanos(nanoTime.getAsLong() - lastReleaseNanos));
      if (remaining.isPositive()) {
        sleeper.sleep(remaining);
      }
    } catch (InterruptedException | RuntimeException e) {
      turn.unlock();
      throw e;
    }
  }

  /** Marks the end of a request and gives the turn up. */
  void release() {
    try {
      lastReleaseNanos = nanoTime.getAsLong();
      released = true;
    } finally {
      turn.unlock();
    }
  }
}
