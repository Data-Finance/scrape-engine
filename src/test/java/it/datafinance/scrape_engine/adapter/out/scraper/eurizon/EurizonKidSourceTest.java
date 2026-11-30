package it.datafinance.scrape_engine.adapter.out.scraper.eurizon;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import it.datafinance.scrape_engine.adapter.out.scraper.common.HttpForbiddenException;
import it.datafinance.scrape_engine.adapter.out.scraper.common.ScraperHttpClient;
import it.datafinance.scrape_engine.application.exception.KidSourceAccessDeniedException;
import it.datafinance.scrape_engine.application.exception.KidSourceUnavailableException;
import it.datafinance.scrape_engine.application.port.out.KidReference;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.ScrapedFile;
import it.datafinance.scrape_engine.domain.model.ScrapedProduct;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class EurizonKidSourceTest {

  private static final byte[] PDF = "%PDF-1.5".getBytes();
  private static final URI CONFIGURED_URL =
      URI.create("https://www.eurizoncapital.com/it-IT/offerta/documentazione");

  private final URI italianKidUrl = downloadUrl("HHGGGE");
  private final URI luxembourgKidUrl = downloadUrl("HHGGEB");
  private final KidReference italianKid =
      new KidReference("Eurizon Investo Smart 10", null, italianKidUrl, "HHGGGE");

  private final ScraperHttpClient client = mock(ScraperHttpClient.class);
  private final EurizonKidSource source =
      new EurizonKidSource(
          client,
          new EurizonPageExtractor(JsonMapper.builder().build()),
          new EurizonScraperProperties(CONFIGURED_URL, Duration.ZERO, 3, "test-agent"));

  @Test
  void should_listOnceEveryKidWithFileId_when_pageHasDuplicatesAndRowsWithoutFileId()
      throws Exception {
    URI otherUrl = URI.create("https://example.com/documents");
    when(client.fetchText(otherUrl)).thenReturn(EurizonFixtures.PAGE);

    List<KidReference> kids = source.listKids(otherUrl);

    // The prospectus listed in the page is not a KID and is not listed
    assertSoftly(softly ->
        softly
            .assertThat(kids)
            .containsExactly(
                new KidReference(
                    "Eurizon Investo Smart 10",
                    null,
                    URI.create(
                        "https://example.com/api/Sitecore/ProductFinderApi/DownloadItalianCountryDocument?documentId=HHGGGE"),
                    "HHGGGE"),
                new KidReference(
                    "Eurizon Fund - Equity Emerging Markets Smart Volatility R",
                    null,
                    URI.create(
                        "https://example.com/api/Sitecore/ProductFinderApi/DownloadItalianCountryDocument?documentId=HHGGEB"),
                    "HHGGEB")));
  }

  @Test
  void should_useConfiguredSiteUrl_when_noOverrideIsGiven() throws Exception {
    when(client.fetchText(CONFIGURED_URL)).thenReturn(EurizonFixtures.PAGE);

    List<KidReference> kids = source.listKids(null);

    assertSoftly(softly -> {
      softly.assertThat(kids).hasSize(2);
      softly
          .assertThat(kids)
          .extracting(KidReference::url)
          .containsExactly(italianKidUrl, luxembourgKidUrl);
      softly.assertThat(source.maxKids()).isEqualTo(3);
      softly.assertThat(source.issuer()).isEqualTo(Issuer.EURIZON);
    });
  }

  @Test
  void should_returnNoKid_when_pageHasNoDataset() throws Exception {
    when(client.fetchText(CONFIGURED_URL)).thenReturn("<html><body></body></html>");

    List<KidReference> kids = source.listKids(null);

    assertSoftly(softly -> softly.assertThat(kids).isEmpty());
  }

  @Test
  void should_throwAccessDenied_when_pageIsForbidden() throws Exception {
    when(client.fetchText(CONFIGURED_URL)).thenThrow(new HttpForbiddenException(CONFIGURED_URL));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> source.listKids(null))
            .isInstanceOf(KidSourceAccessDeniedException.class));
  }

  @Test
  void should_throwUnavailable_when_pageCannotBeFetched() throws Exception {
    when(client.fetchText(CONFIGURED_URL)).thenThrow(new IOException("timeout"));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> source.listKids(null))
            .isInstanceOf(KidSourceUnavailableException.class));
  }

  @Test
  void should_returnProductWithIssuerAndIsinFromFileName_when_kidIsDownloaded() throws Exception {
    ScrapedFile file = new ScrapedFile("55_11788-1_IT0005506610.pdf", PDF);
    when(client.downloadPdf(italianKidUrl)).thenReturn(file);

    Optional<ScrapedProduct> product = source.download(italianKid);

    assertSoftly(softly ->
        softly
            .assertThat(product)
            .contains(
                new ScrapedProduct(
                    Issuer.EURIZON, "Eurizon Investo Smart 10", "IT0005506610", file)));
    assertSoftly(softly ->
        softly
            .assertThatCode(() -> verify(client).downloadPdf(italianKidUrl))
            .doesNotThrowAnyException());
  }

  @Test
  void should_skip_when_fileNameHasNoIsin() throws Exception {
    when(client.downloadPdf(any())).thenReturn(new ScrapedFile("document.pdf", PDF));

    Optional<ScrapedProduct> product = source.download(italianKid);

    assertSoftly(softly -> softly.assertThat(product).isEmpty());
  }

  @Test
  void should_skip_when_downloadFails() throws Exception {
    when(client.downloadPdf(any())).thenThrow(new IOException("HTTP 500"));

    Optional<ScrapedProduct> product = source.download(italianKid);

    assertSoftly(softly -> softly.assertThat(product).isEmpty());
  }

  @Test
  void should_throwAccessDenied_when_downloadIsForbidden() throws Exception {
    when(client.downloadPdf(any())).thenThrow(new HttpForbiddenException(italianKidUrl));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> source.download(italianKid))
            .isInstanceOf(KidSourceAccessDeniedException.class));
  }

  private static URI downloadUrl(String documentId) {
    return URI.create(
        "https://www.eurizoncapital.com/api/Sitecore/ProductFinderApi/DownloadItalianCountryDocument?documentId="
            + documentId);
  }
}
