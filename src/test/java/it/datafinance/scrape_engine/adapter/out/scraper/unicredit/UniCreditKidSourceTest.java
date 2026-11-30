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

class UniCreditKidSourceTest {

  private static final byte[] PDF = "%PDF-1.5".getBytes();
  private static final URI LIST_URL = URI.create("https://www.invest.unicredit.lu/quicksearch?x=1");
  private static final URI KID_URL =
      URI.create(
          "https://docs.data2report.lu/documents/UniCredit/docs/EU_PRIIP_KID_it_it_LU3059551591.pdf");
  private static final URI DOWNLOADS_URL =
      URI.create("https://www.invest.unicredit.lu/bin/downloads.json?productId=499045702");

  private final KidReference kid =
      new KidReference(
          "onemarkets UC Guaranteed Investment IV Fund A", "LU3059551591", KID_URL, "499045702");
  private final ScrapedFile file = new ScrapedFile("EU_PRIIP_KID_it_it_LU3059551591.pdf", PDF);

  private final ScraperHttpClient client = mock(ScraperHttpClient.class);
  private final UniCreditKidSource source =
      new UniCreditKidSource(
          client,
          new UniCreditResponseReader(JsonMapper.builder().build()),
          new UniCreditScraperProperties(
              LIST_URL,
              "https://docs.data2report.lu/documents/UniCredit/docs/EU_PRIIP_KID_it_it_{isin}.pdf",
              "https://www.invest.unicredit.lu/bin/downloads.json?productId={productId}",
              "https://www.invest.unicredit.lu/it/it.html",
              Duration.ZERO,
              5,
              "test-agent"));

  @Test
  void should_listDistinctFundsWithKidUrlBuiltFromIsin_when_quickSearchListsProducts()
      throws Exception {
    when(client.fetchText(LIST_URL)).thenReturn(UniCreditFixtures.QUICK_SEARCH);

    List<KidReference> kids = source.listKids(null);

    assertSoftly(softly -> {
      softly.assertThat(kids).hasSize(2);
      softly.assertThat(kids.getFirst()).isEqualTo(kid);
      softly
          .assertThat(kids.get(1).url())
          .isEqualTo(
              URI.create(
                  "https://docs.data2report.lu/documents/UniCredit/docs/EU_PRIIP_KID_it_it_LU1111111118.pdf"));
      softly.assertThat(source.maxKids()).isEqualTo(5);
      softly.assertThat(source.issuer()).isEqualTo(Issuer.UNICREDIT);
    });
  }

  @Test
  void should_useSiteUrlOverride_when_urlIsGiven() throws Exception {
    URI override = URI.create("https://example.com/other-list");
    when(client.fetchText(override)).thenReturn(UniCreditFixtures.QUICK_SEARCH);

    List<KidReference> kids = source.listKids(override);

    assertSoftly(softly -> softly.assertThat(kids).hasSize(2));
  }

  @Test
  void should_throwAccessDenied_when_quickSearchIsForbidden() throws Exception {
    when(client.fetchText(LIST_URL)).thenThrow(new HttpForbiddenException(LIST_URL));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> source.listKids(null))
            .isInstanceOf(KidSourceAccessDeniedException.class));
  }

  @Test
  void should_throwUnavailable_when_quickSearchReturnsHtml() throws Exception {
    when(client.fetchText(LIST_URL)).thenReturn(UniCreditFixtures.AKAMAI_HTML);

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> source.listKids(null))
            .isInstanceOf(KidSourceUnavailableException.class));
  }

  @Test
  void should_returnProductWithIssuerAndIsinFromList_when_kidIsDownloaded() throws Exception {
    when(client.downloadPdf(KID_URL)).thenReturn(file);

    Optional<ScrapedProduct> product = source.download(kid);

    assertSoftly(softly ->
        softly
            .assertThat(product)
            .contains(
                new ScrapedProduct(
                    Issuer.UNICREDIT,
                    "onemarkets UC Guaranteed Investment IV Fund A",
                    "LU3059551591",
                    file)));
  }

  @Test
  void should_downloadKidListedInDownloadsJson_when_conventionalUrlIs404() throws Exception {
    URI resolved =
        URI.create(
            "https://www.invest.unicredit.lu/content/si-relaunch/it/it/productpage.pdf?document=KID_LU3059551591.pdf");
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpStatusException(404, KID_URL));
    when(client.fetchText(DOWNLOADS_URL)).thenReturn(UniCreditFixtures.DOWNLOADS_RELATIVE_KID);
    when(client.downloadPdf(resolved)).thenReturn(new ScrapedFile("productpage.pdf", PDF));

    Optional<ScrapedProduct> product = source.download(kid);

    assertSoftly(softly ->
        softly
            .assertThat(product)
            .contains(
                new ScrapedProduct(
                    Issuer.UNICREDIT,
                    kid.productName(),
                    "LU3059551591",
                    new ScrapedFile("KID_LU3059551591.pdf", PDF))));
  }

  @Test
  void should_skip_when_404AndDownloadsListNoKid() throws Exception {
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpStatusException(404, KID_URL));
    when(client.fetchText(DOWNLOADS_URL)).thenReturn(UniCreditFixtures.DOWNLOADS_WITHOUT_KID);

    Optional<ScrapedProduct> product = source.download(kid);

    assertSoftly(softly -> softly.assertThat(product).isEmpty());
  }

  @Test
  void should_skip_when_404AndDownloadsPointToSameUrl() throws Exception {
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpStatusException(404, KID_URL));
    when(client.fetchText(DOWNLOADS_URL)).thenReturn(UniCreditFixtures.DOWNLOADS);

    Optional<ScrapedProduct> product = source.download(kid);

    assertSoftly(softly -> softly.assertThat(product).isEmpty());
    assertSoftly(softly ->
        softly
            .assertThatCode(() -> verify(client).downloadPdf(KID_URL))
            .doesNotThrowAnyException());
  }

  @Test
  void should_skipWithoutLookup_when_404AndProductHasNoId() throws Exception {
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpStatusException(404, KID_URL));

    Optional<ScrapedProduct> product =
        source.download(new KidReference(kid.productName(), kid.isin(), KID_URL, null));

    assertSoftly(softly -> softly.assertThat(product).isEmpty());
    assertSoftly(softly ->
        softly
            .assertThatCode(() -> verify(client, never()).fetchText(any()))
            .doesNotThrowAnyException());
  }

  @Test
  void should_skip_when_downloadFailsWithServerError() throws Exception {
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpStatusException(500, KID_URL));

    Optional<ScrapedProduct> product = source.download(kid);

    assertSoftly(softly -> softly.assertThat(product).isEmpty());
    assertSoftly(softly ->
        softly
            .assertThatCode(() -> verify(client, never()).fetchText(any()))
            .doesNotThrowAnyException());
  }

  @Test
  void should_skip_when_downloadFailsWithIOException() throws Exception {
    when(client.downloadPdf(KID_URL)).thenThrow(new IOException("reset"));

    Optional<ScrapedProduct> product = source.download(kid);

    assertSoftly(softly -> softly.assertThat(product).isEmpty());
  }

  @Test
  void should_throwAccessDenied_when_kidDownloadIsForbidden() throws Exception {
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpForbiddenException(KID_URL));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> source.download(kid))
            .isInstanceOf(KidSourceAccessDeniedException.class));
  }

  @Test
  void should_nameFileAfterIsin_when_fallbackUrlHasNoDocumentParameter() throws Exception {
    URI resolved = URI.create("https://www.invest.unicredit.lu/kid");
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpStatusException(404, KID_URL));
    when(client.fetchText(DOWNLOADS_URL))
        .thenReturn("[{\"link\":\"/kid\",\"trackingAction\":\"KID\"}]");
    when(client.downloadPdf(resolved)).thenReturn(new ScrapedFile("productpage.pdf", PDF));

    Optional<ScrapedProduct> product = source.download(kid);

    assertSoftly(softly ->
        softly
            .assertThat(product)
            .map(p -> p.file().fileName())
            .contains("EU_PRIIP_KID_it_it_LU3059551591.pdf"));
  }

  @Test
  void should_skip_when_downloadsLinkIsNotAValidUri() throws Exception {
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpStatusException(404, KID_URL));
    when(client.fetchText(DOWNLOADS_URL))
        .thenReturn("[{\"link\":\"http://bad host/kid.pdf\",\"trackingAction\":\"KID\"}]");

    Optional<ScrapedProduct> product = source.download(kid);

    assertSoftly(softly -> softly.assertThat(product).isEmpty());
  }

  @Test
  void should_throwAccessDenied_when_downloadsJsonIsForbidden() throws Exception {
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpStatusException(404, KID_URL));
    when(client.fetchText(DOWNLOADS_URL)).thenThrow(new HttpForbiddenException(DOWNLOADS_URL));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> source.download(kid))
            .isInstanceOf(KidSourceAccessDeniedException.class));
  }

  @Test
  void should_throwAccessDenied_when_fallbackPdfIsForbidden() throws Exception {
    URI resolved =
        URI.create(
            "https://www.invest.unicredit.lu/content/si-relaunch/it/it/productpage.pdf?document=KID_LU3059551591.pdf");
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpStatusException(404, KID_URL));
    when(client.fetchText(DOWNLOADS_URL)).thenReturn(UniCreditFixtures.DOWNLOADS_RELATIVE_KID);
    when(client.downloadPdf(resolved)).thenThrow(new HttpForbiddenException(resolved));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> source.download(kid))
            .isInstanceOf(KidSourceAccessDeniedException.class));
  }

  @Test
  void should_skip_when_fallbackPdfFailsWithIOException() throws Exception {
    when(client.downloadPdf(KID_URL)).thenThrow(new HttpStatusException(404, KID_URL));
    when(client.fetchText(DOWNLOADS_URL)).thenReturn(UniCreditFixtures.DOWNLOADS_RELATIVE_KID);
    when(client.downloadPdf(
            URI.create(
                "https://www.invest.unicredit.lu/content/si-relaunch/it/it/productpage.pdf?document=KID_LU3059551591.pdf")))
        .thenThrow(new IOException("reset"));

    Optional<ScrapedProduct> product = source.download(kid);

    assertSoftly(softly -> softly.assertThat(product).isEmpty());
  }

  @Test
  void should_dropRowsWithMissingFields_when_quickSearchHasIncompleteProducts() throws Exception {
    when(client.fetchText(LIST_URL))
        .thenReturn(
            """
            {"quickSearchProductsResults":[
            {"isin":"LU9999999990","fund":true},
            {"id":1,"name":"No fund flag","isin":"LU1111111118"},
            {"id":499045702,"name":"Fund A","isin":"LU3059551591","fund":true}]}
            """);

    List<KidReference> kids = source.listKids(null);

    assertSoftly(softly ->
        softly.assertThat(kids).extracting(KidReference::isin).containsExactly("LU3059551591"));
  }
}
