package it.datafinance.scrape_engine.application.port.out;

import it.datafinance.scrape_engine.domain.model.CatalogProduct;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.Product;
import it.datafinance.scrape_engine.domain.model.ProductScrape;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** The product catalog, unique per issuer and ISIN. */
public interface ProductRepository {

  /**
   * Creates or refreshes the product as active and listed at {@code listedAt}. The update time
   * never goes back.
   */
  void markListed(Product product, String runId, Instant listedAt);

  /** Sets the latest scrape of the product; false when the product does not exist. */
  boolean recordScrape(Issuer issuer, String isin, ProductScrape scrape);

  /** How many products of the issuer are active. */
  long countActive(Issuer issuer);

  /** How many active products of the issuer were last listed before {@code listedAt}. */
  long countActiveListedBefore(Issuer issuer, Instant listedAt);

  /**
   * Deactivates the issuer's active products last listed before {@code listedAt}; returns how many.
   */
  long deactivateListedBefore(Issuer issuer, Instant listedAt);

  List<CatalogProduct> findByIssuerAndIsins(Issuer issuer, Collection<String> isins);

  Optional<CatalogProduct> find(Issuer issuer, String isin);
}
