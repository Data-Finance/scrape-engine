package it.datafinance.scrape_engine.adapter.out.scraper.unicredit;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import it.datafinance.scrape_engine.adapter.out.scraper.common.HttpForbiddenException;
import it.datafinance.scrape_engine.adapter.out.scraper.common.HttpStatusException;
import it.datafinance.scrape_engine.adapter.out.scraper.common.ScraperHttpClient;
import it.datafinance.scrape_engine.application.exception.IssuerSiteAccessDeniedException;
import it.datafinance.scrape_engine.application.port.out.KidDownload;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.Product;
import it.datafinance.scrape_engine.domain.model.ScrapedFile;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class UniCreditKidDownloaderTest {

  private static final byte[] PDF = "%PDF-1.5".getBytes();
  private static final URI KID_URL =
      URI.create(
          "https://docs.data2report.lu/documents/UniCredit/docs/EU_PRIIP_KID_it_it_LU3059551591.pdf");
  private static final URI DOWNLOADS_URL =
      URI.create("https://www.invest.unicredit.lu/bin/downloads.json?productId=499045702");
  private static final URI RESOLVED =
      URI.create(
          "https://www.invest.unicredit.lu/content/si-relaunch/it/it/productpage.pdf?document=KID_LU3059551591.pdf");

  private final Product product =
      new Product(Issuer.UNICREDIT, "LU3059551591", "Fund A", KID_URL, "499045702");
  private final ScraperHttpClient client = mock(ScraperHttpClient.class);
  private final UniCreditKidDownloader downloader =
      new UniCreditKidDownloader(
          client,
          new UniCreditResponseReader(JsonMapper.builder().build()),
          new UniCreditScraperProperties(
              URI.create("https://www.invest.unicredit.lu/quicksearch"),
              "https://docs.data2report.lu/documents/UniCredit/docs/EU_PRIIP_KID_it_it_{isin}.pdf",
              "https://www.invest.unicredit.lu/bin/downloads.json?productId={productId}",
              "https://www.invest.unicredit.lu/it/it.html",
              Duration.ZERO,
              "test-agent"));

  @Test
  void should_returnDownloaded_when_kidIsAtConventionalUrl() throws Exception {
    ScrapedFile file = new ScrapedFile("EU_PRIIP_KID_it_it_LU3059551591.pdf", PDF);
    when(client.downloadPdf(KID_URL)).thenReturn(file);

    KidDownload result = downloader.download(product);

    assertSoftly(softly -> {
      softly.assertThat(downloader.issuer()).isEqualTo(Issuer.UNICREDIT);
      softly.assertThat(result).isEqualTo(new KidDownload.Downloaded(file));
    });
  }

  @Test
  void should_downloadKidListedInDownloadsJson_when_conventionalUrlIs404() throws Exception {
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpStatusException(404, KID_URL));
    when(client.fetchText(DOWNLOADS_URL)).thenReturn(UniCreditFixtures.DOWNLOADS_RELATIVE_KID);
    when(client.downloadPdf(RESOLVED)).thenReturn(new ScrapedFile("productpage.pdf", PDF));

    KidDownload result = downloader.download(product);

    assertSoftly(softly ->
        softly
            .assertThat(result)
            .isEqualTo(new KidDownload.Downloaded(new ScrapedFile("KID_LU3059551591.pdf", PDF))));
  }

  @Test
  void should_fail_when_404AndDownloadsListNoKid() throws Exception {
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpStatusException(404, KID_URL));
    when(client.fetchText(DOWNLOADS_URL)).thenReturn(UniCreditFixtures.DOWNLOADS_WITHOUT_KID);

    String reason = failure(downloader.download(product));
    assertSoftly(softly -> softly.assertThat(reason).contains("downloads.json lists no KID"));
  }

  @Test
  void should_fail_when_404AndDownloadsPointToSameUrl() throws Exception {
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpStatusException(404, KID_URL));
    when(client.fetchText(DOWNLOADS_URL)).thenReturn(UniCreditFixtures.DOWNLOADS);

    String reason = failure(downloader.download(product));
    assertSoftly(softly -> softly.assertThat(reason).contains("same URL"));
  }

  @Test
  void should_fail_when_productHasNoSourceIdForFallback() throws Exception {
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpStatusException(404, KID_URL));

    KidDownload result =
        downloader.download(new Product(Issuer.UNICREDIT, "LU3059551591", "Fund A", KID_URL, null));

    assertSoftly(softly -> softly.assertThat(failure(result)).contains("no id"));
    verifyNoFetch();
  }

  @Test
  void should_fail_when_downloadFailsWithServerError() throws Exception {
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpStatusException(500, KID_URL));

    KidDownload result = downloader.download(product);
    assertSoftly(softly -> softly.assertThat(result).isInstanceOf(KidDownload.Failed.class));
    verifyNoFetch();
  }

  @Test
  void should_fail_when_downloadFailsWithIOException() throws Exception {
    when(client.downloadPdf(KID_URL)).thenThrow(new IOException("reset"));

    String reason = failure(downloader.download(product));
    assertSoftly(softly -> softly.assertThat(reason).contains("reset"));
  }

  @Test
  void should_throwAccessDenied_when_kidDownloadIsForbidden() throws Exception {
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpForbiddenException(KID_URL));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> downloader.download(product))
            .isInstanceOf(IssuerSiteAccessDeniedException.class));
  }

  @Test
  void should_throwAccessDenied_when_downloadsJsonIsForbidden() throws Exception {
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpStatusException(404, KID_URL));
    when(client.fetchText(DOWNLOADS_URL)).thenThrow(new HttpForbiddenException(DOWNLOADS_URL));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> downloader.download(product))
            .isInstanceOf(IssuerSiteAccessDeniedException.class));
  }

  @Test
  void should_nameFileAfterIsin_when_fallbackUrlHasNoDocumentParameter() throws Exception {
    URI resolved = URI.create("https://www.invest.unicredit.lu/kid");
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpStatusException(404, KID_URL));
    when(client.fetchText(DOWNLOADS_URL))
        .thenReturn("[{\"link\":\"/kid\",\"trackingAction\":\"KID\"}]");
    when(client.downloadPdf(resolved)).thenReturn(new ScrapedFile("productpage.pdf", PDF));

    KidDownload result = downloader.download(product);

    assertSoftly(softly ->
        softly
            .assertThat(result)
            .isEqualTo(
                new KidDownload.Downloaded(
                    new ScrapedFile("EU_PRIIP_KID_it_it_LU3059551591.pdf", PDF))));
  }

  @Test
  void should_fail_when_downloadsLinkIsNotAValidUri() throws Exception {
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpStatusException(404, KID_URL));
    when(client.fetchText(DOWNLOADS_URL))
        .thenReturn("[{\"link\":\"http://bad host/kid.pdf\",\"trackingAction\":\"KID\"}]");

    String reason = failure(downloader.download(product));
    assertSoftly(softly -> softly.assertThat(reason).contains("not a valid URI"));
  }

  private void verifyNoFetch() throws Exception {
    verify(client, never()).fetchText(any());
  }

  private static String failure(KidDownload download) {
    return download instanceof KidDownload.Failed failed ? failed.reason() : "";
  }
}
