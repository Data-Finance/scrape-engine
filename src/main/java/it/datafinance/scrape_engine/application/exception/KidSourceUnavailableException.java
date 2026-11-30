package it.datafinance.scrape_engine.application.exception;

/** The list of KIDs of an issuer could not be fetched. */
public class KidSourceUnavailableException extends RuntimeException {

  public KidSourceUnavailableException(String message, Throwable cause) {
    super(message, cause);
  }
}
