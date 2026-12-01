package it.datafinance.scrape_engine.application.port.in;

import it.datafinance.scrape_engine.application.exception.IssuerNotSupportedException;
import it.datafinance.scrape_engine.application.exception.ScrapeQueueFullException;
import it.datafinance.scrape_engine.domain.model.Issuer;
import java.util.List;

public interface ScrapeProductsUseCase {

  /**
   * Checks the ISINs against the catalog and queues a run for the accepted ones. No run is queued
   * when none is accepted.
   *
   * @throws IssuerNotSupportedException when the issuer has no KID downloader
   * @throws ScrapeQueueFullException when too many runs are waiting
   */
  ScrapeSubmission submit(Issuer issuer, List<String> isins);
}
