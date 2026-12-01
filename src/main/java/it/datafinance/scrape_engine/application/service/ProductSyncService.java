package it.datafinance.scrape_engine.application.service;

import it.datafinance.scrape_engine.application.ApplicationService;
import it.datafinance.scrape_engine.application.exception.IssuerSiteAccessDeniedException;
import it.datafinance.scrape_engine.application.exception.IssuerSiteUnavailableException;
import it.datafinance.scrape_engine.application.port.in.SyncProductsUseCase;
import it.datafinance.scrape_engine.application.port.out.ProductListProvider;
import it.datafinance.scrape_engine.application.port.out.ProductStaging;
import it.datafinance.scrape_engine.application.port.out.ScrapeRunQueue;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.Product;
import it.datafinance.scrape_engine.domain.model.ProductEvent;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Lists an issuer's products in a queued run and stages one event per product. A non-empty listing
 * ends with a completion event, which lets the catalog deactivate the products no longer offered.
 */
@ApplicationService
class ProductSyncService implements SyncProductsUseCase {

  private static final Logger log = LoggerFactory.getLogger(ProductSyncService.class);

  private final IssuerRegistry<ProductListProvider> providers;
  private final ProductStaging staging;
  private final ScrapeRunQueue queue;
  private final Clock clock;

  ProductSyncService(
      List<ProductListProvider> providers,
      ProductStaging staging,
      ScrapeRunQueue queue,
      Clock clock) {
    this.providers = new IssuerRegistry<>(providers, "product list provider");
    this.staging = staging;
    this.queue = queue;
    this.clock = clock;
  }

  @Override
  public String submit(Issuer issuer) {
    ProductListProvider provider = providers.require(issuer);
    String runId = UUID.randomUUID().toString();
    queue.enqueue("sync " + issuer + " " + runId, () -> sync(provider, runId));
    return runId;
  }

  void sync(ProductListProvider provider, String runId) {
    Issuer issuer = provider.issuer();
    List<Product> listed;
    try {
      listed = provider.listProducts();
    } catch (IssuerSiteAccessDeniedException e) {
      log.warn("Sync {} {} stopped: {}", issuer, runId, e.getMessage());
      return;
    } catch (IssuerSiteUnavailableException e) {
      log.warn("Sync {} {}: the product list could not be fetched", issuer, runId, e);
      return;
    } catch (RuntimeException e) {
      log.error("Sync {} {}: the product list failed unexpectedly", issuer, runId, e);
      return;
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      log.warn("Sync {} {} interrupted while listing", issuer, runId);
      return;
    }
    Instant listedAt = clock.instant();
    Map<String, ProductEvent> events = new LinkedHashMap<>();
    for (Product product : listed) {
      if (events.putIfAbsent(product.isin(), new ProductEvent.Listed(product, runId, listedAt))
          != null) {
        log.debug("Sync {} {}: duplicate ISIN {} ignored", issuer, runId, product.isin());
      }
    }
    boolean complete = !events.isEmpty();
    List<ProductEvent> toAppend = new ArrayList<>(events.values());
    if (complete) {
      toAppend.add(new ProductEvent.ListingCompleted(issuer, runId, listedAt));
    }
    try {
      staging.append(toAppend);
    } catch (RuntimeException e) {
      log.error("Sync {} {}: {} events could not be staged", issuer, runId, toAppend.size(), e);
      return;
    }
    log.info(
        "Sync {} {} done: {} products listed, listing {}",
        issuer,
        runId,
        events.size(),
        complete ? "complete" : "empty, nothing will be deactivated");
  }
}
