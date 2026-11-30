package it.datafinance.scrape_engine.adapter.out.scraper.unicredit;

import it.datafinance.scrape_engine.adapter.out.scraper.common.HttpForbiddenException;
import it.datafinance.scrape_engine.adapter.out.scraper.common.HttpStatusException;
import it.datafinance.scrape_engine.adapter.out.scraper.common.Isin;
import it.datafinance.scrape_engine.adapter.out.scraper.common.ScraperHttpClient;
import it.datafinance.scrape_engine.adapter.out.scraper.unicredit.dto.UniCreditProductDto;
import it.datafinance.scrape_engine.application.exception.KidSourceAccessDeniedException;
import it.datafinance.scrape_engine.application.exception.KidSourceUnavailableException;
import it.datafinance.scrape_engine.application.port.out.KidReference;
import it.datafinance.scrape_engine.application.port.out.KidSource;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.ScrapedFile;
import it.datafinance.scrape_engine.domain.model.ScrapedProduct;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The KIDs of the UniCredit (onemarkets) funds. The quick search lists every fund with its ISIN,
 * and the KID is at a URL built from the ISIN. Only when it is not there, the downloads of the
 * product tell where it is.
 */
class UniCreditKidSource implements KidSource {

  private static final Logger log = LoggerFactory.getLogger(UniCreditKidSource.class);

  private static final int NOT_FOUND = 404;
  private static final String DOCUMENT_PARAMETER = "document=";

  private final ScraperHttpClient client;
  private final UniCreditResponseReader reader;
  private final UniCreditScraperProperties properties;

  UniCreditKidSource(
      ScraperHttpClient client,
      UniCreditResponseReader reader,
      UniCreditScraperProperties properties) {
    this.client = client;
    this.reader = reader;
    this.properties = properties;
  }

  @Override
  public Issuer issuer() {
    return Issuer.UNICREDIT;
  }

  @Override
  public int maxKids() {
    return properties.maxKids();
  }

  @Override
  public List<KidReference> listKids(@Nullable URI siteUrl) throws InterruptedException {
    URI listUrl = siteUrl != null ? siteUrl : properties.listUrl();
    try {
      List<UniCreditProductDto> products = reader.readProducts(client.fetchText(listUrl));
      List<KidReference> kids = distinctFunds(products);
      log.info(
          "UniCredit quick search lists {} products, {} distinct funds with a valid ISIN",
          products.size(),
          kids.size());
      return kids;
    } catch (HttpForbiddenException e) {
      throw accessDenied(e);
    } catch (IOException e) {
      throw new KidSourceUnavailableException("Impossible to fetch the UniCredit fund list", e);
    }
  }

  @Override
  public Optional<ScrapedProduct> download(KidReference kid) throws InterruptedException {
    try {
      return Optional.of(product(kid, kid.url(), client.downloadPdf(kid.url())));
    } catch (HttpForbiddenException e) {
      throw accessDenied(e);
    } catch (HttpStatusException e) {
      if (e.status() != NOT_FOUND) {
        return skipped(kid, e);
      }
      return downloadFromDownloadsJson(kid);
    } catch (IOException e) {
      return skipped(kid, e);
    }
  }

  /** The KID is not at the conventional URL: the downloads of the product say where it is. */
  private Optional<ScrapedProduct> downloadFromDownloadsJson(KidReference kid)
      throws InterruptedException {
    log.info("UniCredit KID {} not at {}, looking it up in downloads.json", kid.isin(), kid.url());
    if (kid.sourceId() == null) {
      log.warn(
          "UniCredit KID {} skipped: the product has no id to look its downloads up", kid.isin());
      return Optional.empty();
    }
    try {
      URI downloadsUrl = properties.downloadsUrl(kid.sourceId());
      Optional<String> link = reader.readKidLink(client.fetchText(downloadsUrl));
      if (link.isEmpty()) {
        log.warn("UniCredit KID {} skipped: downloads.json lists no KID", kid.isin());
        return Optional.empty();
      }
      URI resolved = downloadsUrl.resolve(link.get());
      if (resolved.equals(kid.url())) {
        log.warn("UniCredit KID {} skipped: downloads.json points to the same URL", kid.isin());
        return Optional.empty();
      }
      return Optional.of(product(kid, resolved, client.downloadPdf(resolved)));
    } catch (HttpForbiddenException e) {
      throw accessDenied(e);
    } catch (IOException e) {
      return skipped(kid, e);
    } catch (IllegalArgumentException e) {
      log.warn(
          "UniCredit KID {} skipped: downloads.json link is not a valid URI ({})",
          kid.isin(),
          e.getMessage());
      return Optional.empty();
    }
  }

  private static KidSourceAccessDeniedException accessDenied(HttpForbiddenException e) {
    return new KidSourceAccessDeniedException(
        "UniCredit denied access ("
            + e.getMessage()
            + "), probably because of bot protection or rate limiting",
        e);
  }

  /**
   * A KID found through downloads.json may be served by a generic URL, which names the file after
   * the page. Such a file is named after its {@code document} parameter, or after the ISIN.
   */
  private static ScrapedFile named(ScrapedFile file, URI source, String isin) {
    if (file.fileName().contains(isin)) {
      return file;
    }
    String query = source.getQuery() == null ? "" : source.getQuery();
    for (String parameter : query.split("&")) {
      if (parameter.startsWith(DOCUMENT_PARAMETER)
          && parameter.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
        return new ScrapedFile(parameter.substring(DOCUMENT_PARAMETER.length()), file.data());
      }
    }
    return new ScrapedFile("EU_PRIIP_KID_it_it_" + isin + ".pdf", file.data());
  }

  private static ScrapedProduct product(KidReference kid, URI source, ScrapedFile file) {
    // The quick search lists every fund with its ISIN
    String isin = Objects.requireNonNull(kid.isin(), "UniCredit KIDs are listed with their ISIN");
    return new ScrapedProduct(Issuer.UNICREDIT, kid.productName(), isin, named(file, source, isin));
  }

  private static Optional<ScrapedProduct> skipped(KidReference kid, IOException e) {
    log.warn(
        "UniCredit KID {} ({}) skipped: download failed ({})",
        kid.productName(),
        kid.isin(),
        e.toString());
    return Optional.empty();
  }

  private List<KidReference> distinctFunds(List<UniCreditProductDto> products) {
    Set<String> seen = new HashSet<>();
    List<KidReference> kids = new ArrayList<>();
    for (UniCreditProductDto product : products) {
      String name = product.name();
      Long id = product.id();
      String isin = product.isin();
      if (name == null || id == null || product.fund() == null) {
        log.debug("UniCredit product {} dropped: it has no id, name or fund flag", product);
      } else if (!product.fund()) {
        log.debug("UniCredit product {} dropped: not a fund", name);
      } else if (isin == null || !Isin.isValid(isin)) {
        log.debug("UniCredit product {} dropped: no valid ISIN ({})", name, isin);
      } else if (!seen.add(isin)) {
        log.debug("UniCredit product {} dropped: duplicate ISIN {}", name, isin);
      } else {
        kids.add(new KidReference(name, isin, properties.kidUrl(isin), String.valueOf(id)));
      }
    }
    return kids;
  }
}
