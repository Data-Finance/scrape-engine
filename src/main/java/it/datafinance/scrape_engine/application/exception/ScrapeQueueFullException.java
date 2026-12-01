package it.datafinance.scrape_engine.application.exception;

/** Too many sync or scrape runs are already waiting. */
public class ScrapeQueueFullException extends RuntimeException {

  public ScrapeQueueFullException(String message) {
    super(message);
  }
}
