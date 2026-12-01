package it.datafinance.scrape_engine.application.port.out;

import it.datafinance.scrape_engine.domain.model.Issuer;

/** An implementation that serves one issuer. */
public interface IssuerSpecific {

  Issuer issuer();
}
