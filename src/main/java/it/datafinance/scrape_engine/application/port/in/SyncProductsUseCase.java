package it.datafinance.scrape_engine.application.port.in;

import it.datafinance.scrape_engine.application.exception.IssuerNotSupportedException;
import it.datafinance.scrape_engine.application.exception.ScrapeQueueFullException;
import it.datafinance.scrape_engine.domain.model.Issuer;

public interface SyncProductsUseCase {

  /**
   * Queues a run that lists the issuer's products and returns its id.
   *
   * @throws IssuerNotSupportedException when the issuer has no product list provider
   * @throws ScrapeQueueFullException when too many runs are waiting
   */
  String submit(Issuer issuer);
}
