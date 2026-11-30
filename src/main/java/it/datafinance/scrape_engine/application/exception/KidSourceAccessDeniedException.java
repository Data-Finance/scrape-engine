package it.datafinance.scrape_engine.application.exception;

/** An issuer's site refused a request, typically because of bot protection or rate limiting. */
public class KidSourceAccessDeniedException extends RuntimeException {

  public KidSourceAccessDeniedException(String message, Throwable cause) {
    super(message, cause);
  }
}
