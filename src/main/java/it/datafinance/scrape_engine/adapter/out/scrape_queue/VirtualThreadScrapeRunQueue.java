package it.datafinance.scrape_engine.adapter.out.scrape_queue;

import it.datafinance.scrape_engine.adapter.out.scrape_queue.config.ScrapeQueueProperties;
import it.datafinance.scrape_engine.application.exception.ScrapeQueueFullException;
import it.datafinance.scrape_engine.application.port.out.ScrapeRunQueue;
import java.time.Duration;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/**
 * Runs one task at a time, in submission order, on a virtual thread. One at a time because the
 * OpenAI calls are rate limited and a site must never be hit by two runs at once. Waiting tasks are
 * kept in memory and lost on restart.
 */
@Component
class VirtualThreadScrapeRunQueue implements ScrapeRunQueue, SmartLifecycle {

  private static final Logger log = LoggerFactory.getLogger(VirtualThreadScrapeRunQueue.class);

  private final int capacity;
  private final Duration stopTimeout;
  private final ThreadPoolExecutor executor;

  VirtualThreadScrapeRunQueue(ScrapeQueueProperties properties) {
    this.capacity = properties.capacity();
    this.stopTimeout = properties.stopTimeout();
    this.executor =
        new ThreadPoolExecutor(
            1,
            1,
            0,
            TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(capacity),
            Thread.ofVirtual().name("scrape-run-", 0).factory(),
            new ThreadPoolExecutor.AbortPolicy());
  }

  @Override
  public void enqueue(String name, Runnable run) {
    try {
      executor.execute(() -> runNamed(name, run));
    } catch (RejectedExecutionException e) {
      throw new ScrapeQueueFullException("Too many scrape runs waiting (" + capacity + ")");
    }
  }

  private static void runNamed(String name, Runnable run) {
    log.info("Run started: {}", name);
    try {
      run.run();
      log.info("Run finished: {}", name);
    } catch (RuntimeException e) {
      log.error("Run failed: {}", name, e);
    }
  }

  /** The executor starts with the first task, there is nothing to start. */
  @Override
  public void start() {}

  /** Interrupts the running run and drops the waiting ones; stops before the Mongo beans close. */
  @Override
  public void stop() {
    executor.shutdownNow();
    try {
      if (!executor.awaitTermination(stopTimeout.toMillis(), TimeUnit.MILLISECONDS)) {
        log.warn("A scrape run did not stop within {}", stopTimeout);
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  @Override
  public boolean isRunning() {
    return !executor.isShutdown();
  }
}
