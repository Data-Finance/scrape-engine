package it.datafinance.scrape_engine.application.service;

import it.datafinance.scrape_engine.application.ApplicationService;
import it.datafinance.scrape_engine.application.exception.KidSourceAccessDeniedException;
import it.datafinance.scrape_engine.application.exception.KidSourceUnavailableException;
import it.datafinance.scrape_engine.application.port.in.ExtractKidDataUseCase;
import it.datafinance.scrape_engine.application.port.in.ScrapeKidsUseCase;
import it.datafinance.scrape_engine.application.port.in.ScrapeResult;
import it.datafinance.scrape_engine.application.port.in.ScrapedProductSummary;
import it.datafinance.scrape_engine.application.port.out.KidReference;
import it.datafinance.scrape_engine.application.port.out.KidSource;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.ScrapedProduct;
import java.net.URI;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The scrape flow shared by every issuer: list the KIDs, download each one and extract its data.
 * What differs between issuers lives in their {@link KidSource}.
 */
@ApplicationService
class KidScrapeService implements ScrapeKidsUseCase {

  private static final Logger log = LoggerFactory.getLogger(KidScrapeService.class);

  private static final int PROGRESS_LOG_INTERVAL = 25;

  private final Map<Issuer, KidSource> sources = new EnumMap<>(Issuer.class);
  private final ExtractKidDataUseCase extractKidData;

  KidScrapeService(List<KidSource> sources, ExtractKidDataUseCase extractKidData) {
    for (KidSource source : sources) {
      if (this.sources.put(source.issuer(), source) != null) {
        throw new IllegalStateException("Two KID sources registered for " + source.issuer());
      }
    }
    this.extractKidData = extractKidData;
  }

  @Override
  public ScrapeResult scrape(Issuer issuer, @Nullable URI siteUrl) {
    KidSource source = sources.get(issuer);
    if (source == null) {
      log.warn("Scrape for {} failed: no KID source is registered for it", issuer);
      return new ScrapeResult.Failed(
          "Impossible to find any parser associated to this corporation", "PARSER.NOT_FOUND");
    }
    log.info("Scrape for {} started on {}", issuer, siteUrl != null ? siteUrl : "configured URL");
    long startedAt = System.nanoTime();
    ScrapeResult result = scrape(source, siteUrl, startedAt);
    logOutcome(issuer, result, elapsedSince(startedAt));
    return result;
  }

  private ScrapeResult scrape(KidSource source, @Nullable URI siteUrl, long startedAt) {
    Issuer issuer = source.issuer();
    String label = label(issuer);
    String prefix = issuer.name();

    List<KidReference> kids;
    try {
      kids = source.listKids(siteUrl);
    } catch (KidSourceAccessDeniedException e) {
      log.warn("{} scrape stopped: {}", label, e.getMessage());
      return new ScrapeResult.Failed(e.getMessage(), prefix + ".ACCESS_DENIED");
    } catch (KidSourceUnavailableException e) {
      log.warn("{} KID list could not be fetched", label, e);
      return new ScrapeResult.Failed(e.getMessage(), prefix + ".PAGE_UNREACHABLE");
    } catch (RuntimeException e) {
      log.error("{} KID list failed unexpectedly", label, e);
      return new ScrapeResult.Failed(
          label + " KID list could not be fetched", prefix + ".PAGE_UNREACHABLE");
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      log.warn("{} scrape interrupted while listing KIDs", label);
      return new ScrapeResult.Failed(label + " scrape interrupted", prefix + ".INTERRUPTED");
    }
    int maxKids = source.maxKids();
    if (maxKids > 0 && kids.size() > maxKids) {
      log.info("{} scrape limited to the first {} of {} KIDs", label, maxKids, kids.size());
      kids = kids.subList(0, maxKids);
    }
    if (kids.isEmpty()) {
      log.warn("{} scrape failed: no KID document found", label);
      return new ScrapeResult.Failed(
          "No KID document found for " + label, prefix + ".KID_NOT_FOUND");
    }

    List<ScrapedProductSummary> summaries = new ArrayList<>();
    try {
      for (int i = 0; i < kids.size(); i++) {
        KidReference kid = kids.get(i);
        log.debug("{} KID {}/{}: downloading {}", label, i + 1, kids.size(), kid.productName());
        Optional<ScrapedProduct> product = download(source, label, kid);
        if (product.isPresent()) {
          extractData(label, product.get());
          summaries.add(summaryOf(product.get()));
        }
        if ((i + 1) % PROGRESS_LOG_INTERVAL == 0) {
          log.info(
              "{} progress: {}/{} KIDs processed, {} downloaded, {} skipped",
              label,
              i + 1,
              kids.size(),
              summaries.size(),
              i + 1 - summaries.size());
        }
      }
    } catch (KidSourceAccessDeniedException e) {
      log.warn(
          "{} access denied after {} of {} KIDs were downloaded: {}",
          label,
          summaries.size(),
          kids.size(),
          e.getMessage());
      return new ScrapeResult.Failed(e.getMessage(), prefix + ".ACCESS_DENIED");
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      log.warn(
          "{} scrape interrupted after {} of {} KIDs were downloaded",
          label,
          summaries.size(),
          kids.size());
      return new ScrapeResult.Failed(label + " scrape interrupted", prefix + ".INTERRUPTED");
    }
    log.info(
        "{} scrape finished in {}: {} of {} KIDs downloaded, {} skipped",
        label,
        elapsedSince(startedAt),
        summaries.size(),
        kids.size(),
        kids.size() - summaries.size());
    if (summaries.isEmpty()) {
      log.warn("{} scrape failed: none of the {} KIDs could be downloaded", label, kids.size());
      return new ScrapeResult.Failed(
          "No " + label + " KID document could be downloaded", prefix + ".DOWNLOAD_FAILED");
    }
    return new ScrapeResult.Success(summaries);
  }

  /**
   * An unexpected failure skips the KID, but a denied access must still stop the run, so it
   * propagates.
   */
  private Optional<ScrapedProduct> download(KidSource source, String label, KidReference kid)
      throws InterruptedException {
    try {
      return source.download(kid);
    } catch (KidSourceAccessDeniedException e) {
      throw e;
    } catch (RuntimeException e) {
      log.error(
          "{} KID {} ({}) skipped: unexpected failure, continuing",
          label,
          kid.productName(),
          kid.isin(),
          e);
      return Optional.empty();
    }
  }

  /** A failing extraction must not stop the scrape: it is logged and the next KID goes on. */
  private void extractData(String label, ScrapedProduct product) {
    try {
      extractKidData.extract(
          product.issuer(),
          product.productName(),
          product.isin(),
          product.file().fileName(),
          product.file().data());
    } catch (RuntimeException e) {
      log.error(
          "{} KID {} data extraction failed, continuing", label, product.file().fileName(), e);
    }
  }

  private static ScrapedProductSummary summaryOf(ScrapedProduct product) {
    return new ScrapedProductSummary(
        product.productName(),
        product.isin(),
        product.file().fileName(),
        product.file().data().length);
  }

  private static String label(Issuer issuer) {
    return switch (issuer) {
      case EURIZON -> "Eurizon";
      case UNICREDIT -> "UniCredit";
    };
  }

  private static Duration elapsedSince(long startedAt) {
    return Duration.ofNanos(System.nanoTime() - startedAt).truncatedTo(ChronoUnit.MILLIS);
  }

  private void logOutcome(Issuer issuer, ScrapeResult result, Duration took) {
    switch (result) {
      case ScrapeResult.Success success ->
          log.info(
              "Scrape for {} succeeded in {}: {} products",
              issuer,
              took,
              success.products().size());
      case ScrapeResult.Failed failed ->
          log.warn(
              "Scrape for {} failed in {}: [{}] {}", issuer, took, failed.code(), failed.message());
    }
  }
}
