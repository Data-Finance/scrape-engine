package it.datafinance.scrape_engine.application.exception;

import it.datafinance.scrape_engine.domain.model.Issuer;

/** No scraper is registered for the issuer, so its products cannot be synced or scraped. */
public class IssuerNotSupportedException extends RuntimeException {

  public IssuerNotSupportedException(Issuer issuer, String kind) {
    super("No " + kind + " registered for " + issuer);
  }
}
