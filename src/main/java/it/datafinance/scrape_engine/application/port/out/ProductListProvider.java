package it.datafinance.scrape_engine.application.port.out;

import it.datafinance.scrape_engine.application.exception.IssuerSiteAccessDeniedException;
import it.datafinance.scrape_engine.application.exception.IssuerSiteUnavailableException;
import it.datafinance.scrape_engine.domain.model.Product;
import java.util.List;

/**
 * Lists every product an issuer publishes. There is one implementation per issuer; supporting
 * another issuer, or another way of obtaining its list, means adding one.
 */
public interface ProductListProvider extends IssuerSpecific {

  /**
   * The issuer's products, distinct by ISIN.
   *
   * @throws IssuerSiteUnavailableException when the list cannot be fetched
   * @throws IssuerSiteAccessDeniedException when the site refuses the request
   */
  List<Product> listProducts() throws InterruptedException;
}
