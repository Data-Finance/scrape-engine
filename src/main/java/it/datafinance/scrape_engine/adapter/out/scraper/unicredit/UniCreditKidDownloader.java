package it.datafinance.scrape_engine.adapter.out.scraper.unicredit;

import it.datafinance.scrape_engine.adapter.out.scraper.common.HttpForbiddenException;
import it.datafinance.scrape_engine.adapter.out.scraper.common.HttpStatusException;
import it.datafinance.scrape_engine.adapter.out.scraper.common.ScraperHttpClient;
import it.datafinance.scrape_engine.application.port.out.KidDownload;
import it.datafinance.scrape_engine.application.port.out.KidDownloader;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.Product;
import it.datafinance.scrape_engine.domain.model.ScrapedFile;
import java.io.IOException;
import java.net.URI;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Downloads the KID of a UniCredit fund from the URL built from its ISIN. Only when it is not
 * there, the downloads of the product tell where it is.
 */
class UniCreditKidDownloader implements KidDownloader {

  private static final Logger log = LoggerFactory.getLogger(UniCreditKidDownloader.class);

  private static final int NOT_FOUND = 404;
  private static final String DOCUMENT_PARAMETER = "document=";

  private final ScraperHttpClient client;
  private final UniCreditResponseReader reader;
  private final UniCreditScraperProperties properties;

  UniCreditKidDownloader(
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
  public KidDownload download(Product product) throws InterruptedException {
    try {
      return downloaded(product, product.kidUrl(), client.downloadPdf(product.kidUrl()));
    } catch (HttpForbiddenException e) {
      throw UniCreditSiteErrors.accessDenied(e);
    } catch (HttpStatusException e) {
      if (e.status() != NOT_FOUND) {
        return failed(product, e);
      }
      return downloadFromDownloadsJson(product);
    } catch (IOException e) {
      return failed(product, e);
    }
  }

  /** The KID is not at the conventional URL: the downloads of the product say where it is. */
  private KidDownload downloadFromDownloadsJson(Product product) throws InterruptedException {
    log.info(
        "UniCredit KID {} not at {}, looking it up in downloads.json",
        product.isin(),
        product.kidUrl());
    String sourceId = product.sourceId();
    if (sourceId == null) {
      return new KidDownload.Failed(
          "KID not found at " + product.kidUrl() + " and the product has no id to look it up");
    }
    try {
      URI downloadsUrl = properties.downloadsUrl(sourceId);
      Optional<String> link = reader.readKidLink(client.fetchText(downloadsUrl));
      if (link.isEmpty()) {
        return new KidDownload.Failed("downloads.json lists no KID");
      }
      URI resolved = downloadsUrl.resolve(link.get());
      if (resolved.equals(product.kidUrl())) {
        return new KidDownload.Failed("downloads.json points to the same URL");
      }
      return downloaded(product, resolved, client.downloadPdf(resolved));
    } catch (HttpForbiddenException e) {
      throw UniCreditSiteErrors.accessDenied(e);
    } catch (IOException e) {
      return failed(product, e);
    } catch (IllegalArgumentException e) {
      return new KidDownload.Failed(
          "downloads.json link is not a valid URI (" + e.getMessage() + ")");
    }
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

  private static KidDownload downloaded(Product product, URI source, ScrapedFile file) {
    return new KidDownload.Downloaded(named(file, source, product.isin()));
  }

  private static KidDownload failed(Product product, IOException e) {
    log.warn("UniCredit KID {} download failed ({})", product.isin(), e.toString());
    return new KidDownload.Failed("Download failed: " + e);
  }
}
