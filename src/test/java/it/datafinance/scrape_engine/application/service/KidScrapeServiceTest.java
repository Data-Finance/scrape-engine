package it.datafinance.scrape_engine.application.service;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import it.datafinance.scrape_engine.application.exception.KidSourceAccessDeniedException;
import it.datafinance.scrape_engine.application.exception.KidSourceUnavailableException;
import it.datafinance.scrape_engine.application.port.in.ExtractKidDataUseCase;
import it.datafinance.scrape_engine.application.port.in.ScrapeResult;
import it.datafinance.scrape_engine.application.port.in.ScrapedProductSummary;
import it.datafinance.scrape_engine.application.port.out.KidReference;
import it.datafinance.scrape_engine.application.port.out.KidSource;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.ScrapedFile;
import it.datafinance.scrape_engine.domain.model.ScrapedProduct;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;

class KidScrapeServiceTest {

  private static final byte[] PDF = "%PDF-1.5".getBytes();
  private static final URI SITE_URL = URI.create("https://example.com/documents");

  private final KidReference kidA = kid("Fund A", "IT0005506610");
  private final KidReference kidB = kid("Fund B", "LU0090981274");

  private final KidSource eurizon = source(Issuer.EURIZON, 0);
  private final ExtractKidDataUseCase extractKidData = mock(ExtractKidDataUseCase.class);
  private final KidScrapeService service = new KidScrapeService(List.of(eurizon), extractKidData);

  @Test
  void should_failWithParserNotFound_when_noSourceIsRegisteredForIssuer() {
    ScrapeResult result = service.scrape(Issuer.UNICREDIT, SITE_URL);

    assertSoftly(softly -> assertFailedWith(softly, result, "PARSER.NOT_FOUND"));
  }

  @Test
  void should_failToStart_when_twoSourcesServeTheSameIssuer() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() ->
                new KidScrapeService(List.of(eurizon, source(Issuer.EURIZON, 0)), extractKidData))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Two KID sources registered for EURIZON"));
  }

  @Test
  void should_returnSummariesOfDownloadedKids_when_sourceListsKids() throws Exception {
    listing(eurizon, kidA, kidB);
    downloading(eurizon, kidA);
    downloading(eurizon, kidB);

    ScrapeResult result = service.scrape(Issuer.EURIZON, SITE_URL);

    assertSoftly(softly ->
        softly
            .assertThat(result)
            .isEqualTo(
                new ScrapeResult.Success(
                    List.of(
                        new ScrapedProductSummary("Fund A", "IT0005506610", "IT0005506610.pdf", 8),
                        new ScrapedProductSummary(
                            "Fund B", "LU0090981274", "LU0090981274.pdf", 8)))));
  }

  @Test
  void should_extractDataWithIssuerForEveryDownloadedKid_when_kidsAreDownloaded() throws Exception {
    KidSource unicredit = source(Issuer.UNICREDIT, 0);
    KidScrapeService unicreditService = new KidScrapeService(List.of(unicredit), extractKidData);
    KidReference reference = kid("Fund U", "LU3059551591");
    listing(unicredit, reference);
    downloading(unicredit, reference);

    unicreditService.scrape(Issuer.UNICREDIT, null);

    assertSoftly(softly ->
        softly
            .assertThatCode(() ->
                verify(extractKidData)
                    .extract(Issuer.UNICREDIT, "Fund U", "LU3059551591", "LU3059551591.pdf", PDF))
            .doesNotThrowAnyException());
  }

  @Test
  void should_continueWithNextKid_when_extractionFails() throws Exception {
    listing(eurizon, kidA, kidB);
    downloading(eurizon, kidA);
    downloading(eurizon, kidB);
    doThrow(new IllegalStateException("db down"))
        .when(extractKidData)
        .extract(eq(Issuer.EURIZON), any(), eq("IT0005506610"), any(), any());

    ScrapeResult result = service.scrape(Issuer.EURIZON, SITE_URL);

    assertSoftly(softly -> {
      softly
          .assertThat(result)
          .isInstanceOfSatisfying(
              ScrapeResult.Success.class,
              success -> softly.assertThat(success.products()).hasSize(2));
      softly
          .assertThatCode(
              () -> verify(extractKidData, times(2)).extract(any(), any(), any(), any(), any()))
          .doesNotThrowAnyException();
    });
  }

  @Test
  void should_notExtract_when_downloadIsSkipped() throws Exception {
    listing(eurizon, kidA);
    when(eurizon.download(kidA)).thenReturn(Optional.empty());

    service.scrape(Issuer.EURIZON, SITE_URL);

    assertSoftly(softly ->
        softly
            .assertThatCode(
                () -> verify(extractKidData, never()).extract(any(), any(), any(), any(), any()))
            .doesNotThrowAnyException());
  }

  @Test
  void should_skipKid_when_sourceReturnsNoProduct() throws Exception {
    listing(eurizon, kidA, kidB);
    when(eurizon.download(kidA)).thenReturn(Optional.empty());
    downloading(eurizon, kidB);

    ScrapeResult result = service.scrape(Issuer.EURIZON, SITE_URL);

    assertSoftly(softly ->
        softly
            .assertThat(result)
            .isInstanceOfSatisfying(
                ScrapeResult.Success.class,
                success ->
                    softly
                        .assertThat(success.products())
                        .extracting(ScrapedProductSummary::isin)
                        .containsExactly("LU0090981274")));
  }

  @Test
  void should_downloadOnlyTheFirstKids_when_limitIsSet() throws Exception {
    KidSource limited = source(Issuer.EURIZON, 1);
    listing(limited, kidA, kidB);
    downloading(limited, kidA);

    ScrapeResult result =
        new KidScrapeService(List.of(limited), extractKidData).scrape(Issuer.EURIZON, SITE_URL);

    assertSoftly(softly -> {
      softly
          .assertThat(result)
          .isInstanceOfSatisfying(
              ScrapeResult.Success.class,
              success -> softly.assertThat(success.products()).hasSize(1));
      softly
          .assertThatCode(() -> verify(limited, never()).download(kidB))
          .doesNotThrowAnyException();
    });
  }

  @Test
  void should_passSiteUrlOverride_when_urlIsGiven() throws Exception {
    listing(eurizon, kidA);
    downloading(eurizon, kidA);

    service.scrape(Issuer.EURIZON, SITE_URL);
    service.scrape(Issuer.EURIZON, null);

    assertSoftly(softly ->
        softly
            .assertThatCode(() -> {
              verify(eurizon).listKids(SITE_URL);
              verify(eurizon).listKids(null);
            })
            .doesNotThrowAnyException());
  }

  @Test
  void should_failWithIssuerPrefixedAccessDenied_when_listIsDenied() throws Exception {
    when(eurizon.listKids(any()))
        .thenThrow(new KidSourceAccessDeniedException("denied", new RuntimeException()));

    assertSoftly(softly ->
        assertFailedWith(
            softly, service.scrape(Issuer.EURIZON, SITE_URL), "EURIZON.ACCESS_DENIED"));
  }

  @Test
  void should_failAndStopDownloading_when_accessIsDeniedDuringDownloads() throws Exception {
    listing(eurizon, kidA, kidB);
    when(eurizon.download(kidA))
        .thenThrow(new KidSourceAccessDeniedException("denied", new RuntimeException()));

    ScrapeResult result = service.scrape(Issuer.EURIZON, SITE_URL);

    assertSoftly(softly -> {
      assertFailedWith(softly, result, "EURIZON.ACCESS_DENIED");
      softly
          .assertThatCode(() -> verify(eurizon, never()).download(kidB))
          .doesNotThrowAnyException();
    });
  }

  @Test
  void should_failWithPageUnreachable_when_listIsUnavailable() throws Exception {
    when(eurizon.listKids(any()))
        .thenThrow(new KidSourceUnavailableException("timeout", new RuntimeException()));

    assertSoftly(softly ->
        assertFailedWith(
            softly, service.scrape(Issuer.EURIZON, SITE_URL), "EURIZON.PAGE_UNREACHABLE"));
  }

  @Test
  void should_failWithKidNotFound_when_sourceListsNoKid() throws Exception {
    listing(eurizon);

    assertSoftly(softly ->
        assertFailedWith(
            softly, service.scrape(Issuer.EURIZON, SITE_URL), "EURIZON.KID_NOT_FOUND"));
  }

  @Test
  void should_failWithDownloadFailed_when_noKidCanBeDownloaded() throws Exception {
    listing(eurizon, kidA);
    when(eurizon.download(kidA)).thenReturn(Optional.empty());

    assertSoftly(softly ->
        assertFailedWith(
            softly, service.scrape(Issuer.EURIZON, SITE_URL), "EURIZON.DOWNLOAD_FAILED"));
  }

  @Test
  void should_failWithInterruptedAndKeepInterruptFlag_when_interrupted() throws Exception {
    listing(eurizon, kidA);
    when(eurizon.download(kidA)).thenThrow(new InterruptedException());

    try {
      ScrapeResult result = service.scrape(Issuer.EURIZON, SITE_URL);

      assertSoftly(softly -> {
        assertFailedWith(softly, result, "EURIZON.INTERRUPTED");
        softly.assertThat(Thread.currentThread().isInterrupted()).isTrue();
      });
    } finally {
      Thread.interrupted();
    }
  }

  @Test
  void should_continueWithNextKid_when_downloadThrowsUnexpectedly() throws Exception {
    listing(eurizon, kidA, kidB);
    when(eurizon.download(kidA)).thenThrow(new IllegalStateException("boom"));
    downloading(eurizon, kidB);

    ScrapeResult result = service.scrape(Issuer.EURIZON, SITE_URL);

    assertSoftly(softly ->
        softly
            .assertThat(result)
            .isInstanceOfSatisfying(
                ScrapeResult.Success.class,
                success ->
                    softly
                        .assertThat(success.products())
                        .extracting(ScrapedProductSummary::isin)
                        .containsExactly("LU0090981274")));
  }

  @Test
  void should_failWithPageUnreachable_when_listThrowsUnexpectedly() throws Exception {
    when(eurizon.listKids(any())).thenThrow(new IllegalStateException("boom"));

    assertSoftly(softly ->
        assertFailedWith(
            softly, service.scrape(Issuer.EURIZON, SITE_URL), "EURIZON.PAGE_UNREACHABLE"));
  }

  @Test
  void should_failWithInterruptedAndKeepInterruptFlag_when_listIsInterrupted() throws Exception {
    when(eurizon.listKids(any())).thenThrow(new InterruptedException());

    try {
      ScrapeResult result = service.scrape(Issuer.EURIZON, SITE_URL);

      assertSoftly(softly -> {
        assertFailedWith(softly, result, "EURIZON.INTERRUPTED");
        softly.assertThat(Thread.currentThread().isInterrupted()).isTrue();
      });
    } finally {
      Thread.interrupted();
    }
  }

  @Test
  void should_useUniCreditCodes_when_issuerIsUnicredit() throws Exception {
    KidSource unicredit = source(Issuer.UNICREDIT, 0);
    listing(unicredit);

    ScrapeResult result =
        new KidScrapeService(List.of(unicredit), extractKidData).scrape(Issuer.UNICREDIT, null);

    assertSoftly(softly -> assertFailedWith(softly, result, "UNICREDIT.KID_NOT_FOUND"));
  }

  private static void assertFailedWith(SoftAssertions softly, ScrapeResult result, String code) {
    softly
        .assertThat(result)
        .isInstanceOfSatisfying(
            ScrapeResult.Failed.class, failed -> softly.assertThat(failed.code()).isEqualTo(code));
  }

  private static KidSource source(Issuer issuer, int maxKids) {
    KidSource source = mock(KidSource.class);
    when(source.issuer()).thenReturn(issuer);
    when(source.maxKids()).thenReturn(maxKids);
    return source;
  }

  private static void listing(KidSource source, KidReference... kids) throws InterruptedException {
    when(source.listKids(any())).thenReturn(List.of(kids));
  }

  private static void downloading(KidSource source, KidReference kid) throws InterruptedException {
    Issuer issuer = source.issuer();
    String isin = kid.isin();
    ScrapedProduct product =
        new ScrapedProduct(issuer, kid.productName(), isin, new ScrapedFile(isin + ".pdf", PDF));
    when(source.download(kid)).thenReturn(Optional.of(product));
  }

  private static KidReference kid(String name, String isin) {
    return new KidReference(name, isin, URI.create("https://example.com/" + isin + ".pdf"), null);
  }
}
