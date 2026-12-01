package it.datafinance.scrape_engine.application.service;

import it.datafinance.scrape_engine.application.ApplicationService;
import it.datafinance.scrape_engine.application.port.in.ApplyProductEventUseCase;
import it.datafinance.scrape_engine.application.port.out.ProductRepository;
import it.datafinance.scrape_engine.application.settings.ProductCatalogSettings;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.ProductEvent;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Applies staged product events to the catalog. Every branch is a single, idempotent write. */
@ApplicationService
class ProductEventService implements ApplyProductEventUseCase {

  private static final Logger log = LoggerFactory.getLogger(ProductEventService.class);

  private final ProductRepository products;
  private final ProductCatalogSettings settings;

  ProductEventService(ProductRepository products, ProductCatalogSettings settings) {
    this.products = products;
    this.settings = settings;
  }

  @Override
  public void apply(ProductEvent event) {
    switch (event) {
      case ProductEvent.Listed listed ->
          products.markListed(listed.product(), listed.runId(), listed.occurredAt());
      case ProductEvent.Scraped scraped -> {
        if (!products.recordScrape(scraped.issuer(), scraped.isin(), scraped.scrape())) {
          log.warn(
              "Scrape outcome of {} {} dropped: product unknown", scraped.issuer(), scraped.isin());
        }
      }
      case ProductEvent.ListingCompleted completed ->
          deactivate(completed.issuer(), completed.runId(), completed.occurredAt());
    }
  }

  /** A listing that would deactivate too many products is more likely truncated than right. */
  private void deactivate(Issuer issuer, String runId, Instant listedAt) {
    long stale = products.countActiveListedBefore(issuer, listedAt);
    if (stale == 0) {
      return;
    }
    long active = products.countActive(issuer);
    if (stale > active * settings.maxDeactivationShare()) {
      log.warn(
          "Listing {} of {} would deactivate {} of {} active products (limit {}%): nothing"
              + " deactivated",
          runId, issuer, stale, active, Math.round(settings.maxDeactivationShare() * 100));
      return;
    }
    log.info(
        "Listing {} of {} deactivated {} of {} active products",
        runId,
        issuer,
        products.deactivateListedBefore(issuer, listedAt),
        active);
  }
}
