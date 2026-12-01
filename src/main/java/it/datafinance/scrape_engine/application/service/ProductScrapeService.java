package it.datafinance.scrape_engine.application.service;

import it.datafinance.scrape_engine.application.ApplicationService;
import it.datafinance.scrape_engine.application.exception.IssuerSiteAccessDeniedException;
import it.datafinance.scrape_engine.application.port.in.ExtractKidDataUseCase;
import it.datafinance.scrape_engine.application.port.in.RejectedProduct;
import it.datafinance.scrape_engine.application.port.in.RejectionReason;
import it.datafinance.scrape_engine.application.port.in.ScrapeProductsUseCase;
import it.datafinance.scrape_engine.application.port.in.ScrapeSubmission;
import it.datafinance.scrape_engine.application.port.out.KidDownload;
import it.datafinance.scrape_engine.application.port.out.KidDownloader;
import it.datafinance.scrape_engine.application.port.out.ProductRepository;
import it.datafinance.scrape_engine.application.port.out.ProductStaging;
import it.datafinance.scrape_engine.application.port.out.ScrapeRunQueue;
import it.datafinance.scrape_engine.domain.model.CatalogProduct;
import it.datafinance.scrape_engine.domain.model.Isin;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.KidExtraction;
import it.datafinance.scrape_engine.domain.model.Product;
import it.datafinance.scrape_engine.domain.model.ProductEvent;
import it.datafinance.scrape_engine.domain.model.ProductScrape;
import it.datafinance.scrape_engine.domain.model.ProductScrapeStatus;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Scrapes chosen products of an issuer in a queued run: downloads each KID, extracts its data and
 * stages the outcome, which a failing product never turns into a failing run.
 */
@ApplicationService
class ProductScrapeService implements ScrapeProductsUseCase {

  private static final Logger log = LoggerFactory.getLogger(ProductScrapeService.class);

  private static final int PROGRESS_LOG_INTERVAL = 25;

  private final IssuerRegistry<KidDownloader> downloaders;
  private final ExtractKidDataUseCase extractKidData;
  private final ProductRepository products;
  private final ProductStaging staging;
  private final ScrapeRunQueue queue;
  private final Clock clock;

  ProductScrapeService(
      List<KidDownloader> downloaders,
      ExtractKidDataUseCase extractKidData,
      ProductRepository products,
      ProductStaging staging,
      ScrapeRunQueue queue,
      Clock clock) {
    this.downloaders = new IssuerRegistry<>(downloaders, "KID downloader");
    this.extractKidData = extractKidData;
    this.products = products;
    this.staging = staging;
    this.queue = queue;
    this.clock = clock;
  }

  @Override
  public ScrapeSubmission submit(Issuer issuer, List<String> isins) {
    KidDownloader downloader = downloaders.require(issuer);
    List<RejectedProduct> rejected = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    List<String> candidates = new ArrayList<>();
    for (String raw : isins) {
      String isin = Isin.normalize(raw);
      if (!Isin.isValid(isin)) {
        rejected.add(new RejectedProduct(raw, RejectionReason.INVALID_ISIN));
      } else if (!seen.add(isin)) {
        rejected.add(new RejectedProduct(isin, RejectionReason.DUPLICATE));
      } else {
        candidates.add(isin);
      }
    }
    Map<String, CatalogProduct> found =
        products.findByIssuerAndIsins(issuer, candidates).stream()
            .collect(Collectors.toMap(p -> p.product().isin(), Function.identity()));
    List<Product> accepted = new ArrayList<>();
    for (String isin : candidates) {
      CatalogProduct catalogProduct = found.get(isin);
      if (catalogProduct == null) {
        rejected.add(new RejectedProduct(isin, RejectionReason.UNKNOWN_PRODUCT));
      } else if (!catalogProduct.active()) {
        rejected.add(new RejectedProduct(isin, RejectionReason.INACTIVE_PRODUCT));
      } else {
        accepted.add(catalogProduct.product());
      }
    }
    if (accepted.isEmpty()) {
      return new ScrapeSubmission(null, List.of(), rejected);
    }
    String runId = UUID.randomUUID().toString();
    queue.enqueue("scrape " + issuer + " " + runId, () -> scrape(downloader, accepted, runId));
    return new ScrapeSubmission(runId, accepted.stream().map(Product::isin).toList(), rejected);
  }

  void scrape(KidDownloader downloader, List<Product> toScrape, String runId) {
    Issuer issuer = downloader.issuer();
    int done = 0;
    int succeeded = 0;
    for (int i = 0; i < toScrape.size(); i++) {
      Product product = toScrape.get(i);
      ProductScrape scrape;
      try {
        scrape = scrapeOne(downloader, product, runId);
      } catch (IssuerSiteAccessDeniedException e) {
        log.warn("Scrape {} {} stopped at {}: {}", issuer, runId, product.isin(), e.getMessage());
        stage(product, failure(runId, ProductScrapeStatus.ACCESS_DENIED, e.getMessage()));
        String notAttempted = "Not attempted: " + issuer + " denied access earlier in run " + runId;
        for (Product remaining : toScrape.subList(i + 1, toScrape.size())) {
          stage(remaining, failure(runId, ProductScrapeStatus.ACCESS_DENIED, notAttempted));
        }
        return;
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        log.warn("Scrape {} {} interrupted after {} of {}", issuer, runId, done, toScrape.size());
        return;
      }
      stage(product, scrape);
      done++;
      if (scrape.status() == ProductScrapeStatus.SUCCESS) {
        succeeded++;
      }
      if (done % PROGRESS_LOG_INTERVAL == 0) {
        log.info("Scrape {} {} progress: {}/{}", issuer, runId, done, toScrape.size());
      }
    }
    log.info("Scrape {} {} done: {} of {} products succeeded", issuer, runId, succeeded, done);
  }

  private ProductScrape scrapeOne(KidDownloader downloader, Product product, String runId)
      throws InterruptedException {
    KidDownload download;
    try {
      download = downloader.download(product);
    } catch (IssuerSiteAccessDeniedException e) {
      throw e;
    } catch (RuntimeException e) {
      log.error("Scrape {}: download of {} failed unexpectedly", runId, product.isin(), e);
      return failure(runId, ProductScrapeStatus.DOWNLOAD_FAILED, e.toString());
    }
    return switch (download) {
      case KidDownload.Failed failed ->
          failure(runId, ProductScrapeStatus.DOWNLOAD_FAILED, failed.reason());
      case KidDownload.Downloaded downloaded -> extract(product, downloaded, runId);
    };
  }

  private ProductScrape extract(Product product, KidDownload.Downloaded downloaded, String runId) {
    KidExtraction extraction;
    try {
      extraction =
          extractKidData.extract(
              product.issuer(),
              product.name(),
              product.isin(),
              downloaded.file().fileName(),
              downloaded.file().data());
    } catch (RuntimeException e) {
      log.error("Scrape {}: extraction of {} failed", runId, product.isin(), e);
      return failure(
          runId,
          ProductScrapeStatus.EXTRACTION_FAILED,
          "KID data extraction could not be stored: " + e);
    }
    return switch (extraction.status()) {
      case SUCCESS ->
          new ProductScrape(
              runId, ProductScrapeStatus.SUCCESS, null, extraction.id(), clock.instant());
      case REFUSED ->
          new ProductScrape(
              runId,
              ProductScrapeStatus.REFUSED,
              messageOrDefault(extraction.refusal(), "The model refused the KID"),
              extraction.id(),
              clock.instant());
      case FAILED ->
          new ProductScrape(
              runId,
              ProductScrapeStatus.EXTRACTION_FAILED,
              messageOrDefault(extraction.errorMessage(), "KID data extraction failed"),
              extraction.id(),
              clock.instant());
    };
  }

  private ProductScrape failure(
      String runId, ProductScrapeStatus status, @Nullable String message) {
    return new ProductScrape(
        runId, status, messageOrDefault(message, status.name()), null, clock.instant());
  }

  private static String messageOrDefault(@Nullable String message, String fallback) {
    return message == null || message.isBlank() ? fallback : message;
  }

  /** A product whose outcome cannot be staged is logged and the run goes on. */
  private void stage(Product product, ProductScrape scrape) {
    try {
      staging.append(List.of(new ProductEvent.Scraped(product.issuer(), product.isin(), scrape)));
    } catch (RuntimeException e) {
      log.error("Scrape {}: outcome of {} could not be staged", scrape.runId(), product.isin(), e);
    }
  }
}
