package it.datafinance.scrape_engine.application.port.out;

import it.datafinance.scrape_engine.application.exception.IssuerSiteAccessDeniedException;
import it.datafinance.scrape_engine.domain.model.Product;

/** Downloads the KID of one product of an issuer. */
public interface KidDownloader extends IssuerSpecific {

  /**
   * @throws IssuerSiteAccessDeniedException when the site refuses the request: the run must stop
   */
  KidDownload download(Product product) throws InterruptedException;
}
