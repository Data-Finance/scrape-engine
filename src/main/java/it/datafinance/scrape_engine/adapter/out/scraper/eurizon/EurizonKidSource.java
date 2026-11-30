package it.datafinance.scrape_engine.adapter.out.scraper.eurizon;

import it.datafinance.scrape_engine.adapter.out.scraper.common.HttpForbiddenException;
import it.datafinance.scrape_engine.adapter.out.scraper.common.Isin;
import it.datafinance.scrape_engine.adapter.out.scraper.common.ScraperHttpClient;
import it.datafinance.scrape_engine.adapter.out.scraper.eurizon.dto.EurizonDocumentDto;
import it.datafinance.scrape_engine.application.exception.KidSourceAccessDeniedException;
import it.datafinance.scrape_engine.application.exception.KidSourceUnavailableException;
import it.datafinance.scrape_engine.application.port.out.KidReference;
import it.datafinance.scrape_engine.application.port.out.KidSource;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.ScrapedFile;
import it.datafinance.scrape_engine.domain.model.ScrapedProduct;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The KIDs of the Italian and Luxembourg funds listed in the Eurizon documentation page. The page
 * data has no ISIN: the site puts it in the file name, e.g. 55_11788-1_IT0005506610.pdf.
 */
class EurizonKidSource implements KidSource {

  private static final Logger log = LoggerFactory.getLogger(EurizonKidSource.class);

  private static final String KID_DOC_TYPE = "KID";
  private static final String DOWNLOAD_PATH =
      "/api/Sitecore/ProductFinderApi/DownloadItalianCountryDocument?documentId=";

  private final ScraperHttpClient client;
  private final EurizonPageExtractor extractor;
  private final EurizonScraperProperties properties;

  EurizonKidSource(
      ScraperHttpClient client,
      EurizonPageExtractor extractor,
      EurizonScraperProperties properties) {
    this.client = client;
    this.extractor = extractor;
    this.properties = properties;
  }

  @Override
  public Issuer issuer() {
    return Issuer.EURIZON;
  }

  @Override
  public int maxKids() {
    return properties.maxKids();
  }

  @Override
  public List<KidReference> listKids(@Nullable URI siteUrl) throws InterruptedException {
    URI pageUrl = siteUrl != null ? siteUrl : properties.siteUrl();
    try {
      String html = client.fetchText(pageUrl);
      log.info("Eurizon page fetched ({} characters)", html.length());
      List<EurizonDocumentDto> documents = extractor.extract(html);
      List<KidReference> kids = distinctKids(pageUrl, documents);
      log.info("Eurizon page lists {} documents, {} of them KIDs", documents.size(), kids.size());
      return kids;
    } catch (HttpForbiddenException e) {
      throw new KidSourceAccessDeniedException(
          "Eurizon denied access, probably because of rate limiting", e);
    } catch (IOException e) {
      throw new KidSourceUnavailableException(
          "Impossible to fetch the Eurizon documentation page", e);
    }
  }

  @Override
  public Optional<ScrapedProduct> download(KidReference kid) throws InterruptedException {
    try {
      ScrapedFile file = client.downloadPdf(kid.url());
      Optional<String> isin = Isin.find(file.fileName());
      if (isin.isEmpty()) {
        log.warn(
            "Eurizon KID {} skipped: no ISIN in file name {}", kid.productName(), file.fileName());
        return Optional.empty();
      }
      log.debug(
          "Eurizon KID {} downloaded: {} ({} bytes, ISIN {})",
          kid.productName(),
          file.fileName(),
          file.data().length,
          isin.get());
      return Optional.of(new ScrapedProduct(Issuer.EURIZON, kid.productName(), isin.get(), file));
    } catch (HttpForbiddenException e) {
      throw new KidSourceAccessDeniedException(
          "Eurizon denied access, probably because of rate limiting", e);
    } catch (IOException e) {
      log.warn("Eurizon KID {} skipped: download failed ({})", kid.productName(), e.toString());
      return Optional.empty();
    }
  }

  private List<KidReference> distinctKids(URI pageUrl, List<EurizonDocumentDto> documents) {
    Set<String> seen = new HashSet<>();
    List<KidReference> kids = new ArrayList<>();
    for (EurizonDocumentDto document : documents) {
      String name = document.name();
      String fileId = document.encryptedFileId();
      if (!KID_DOC_TYPE.equals(document.docType())) {
        continue;
      }
      if (name == null || fileId == null) {
        log.debug("Eurizon KID row {} dropped: it has no name or file id", document);
      } else if (seen.add(fileId)) {
        URI url =
            pageUrl.resolve(DOWNLOAD_PATH + URLEncoder.encode(fileId, StandardCharsets.UTF_8));
        kids.add(new KidReference(name, null, url, fileId));
      }
    }
    return kids;
  }
}
