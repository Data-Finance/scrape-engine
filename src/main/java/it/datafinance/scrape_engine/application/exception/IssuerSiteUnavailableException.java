package it.datafinance.scrape_engine.application.exception;

/** The site of an issuer could not be reached, or its answer was unusable. */
public class IssuerSiteUnavailableException extends RuntimeException {

  public IssuerSiteUnavailableException(String message, Throwable cause) {
    super(message, cause);
  }
}
