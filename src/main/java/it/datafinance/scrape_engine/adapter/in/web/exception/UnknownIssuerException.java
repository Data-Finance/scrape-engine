package it.datafinance.scrape_engine.adapter.in.web.exception;

/** The issuer in a request path is not one of the known issuers. */
public class UnknownIssuerException extends RuntimeException {

  public UnknownIssuerException(String slug) {
    super("Unknown issuer " + slug);
  }
}
