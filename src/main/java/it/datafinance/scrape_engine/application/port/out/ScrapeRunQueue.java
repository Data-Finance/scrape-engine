package it.datafinance.scrape_engine.application.port.out;

import it.datafinance.scrape_engine.application.exception.ScrapeQueueFullException;

/** Runs sync and scrape runs one at a time, off the caller's thread. */
public interface ScrapeRunQueue {

  /**
   * Queues the run, which starts after the ones queued before it.
   *
   * @throws ScrapeQueueFullException when too many runs are waiting
   */
  void enqueue(String name, Runnable run);
}
