package it.datafinance.scrape_engine.application.service;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import it.datafinance.scrape_engine.application.exception.IssuerNotSupportedException;
import it.datafinance.scrape_engine.application.exception.IssuerSiteAccessDeniedException;
import it.datafinance.scrape_engine.application.exception.ScrapeQueueFullException;
import it.datafinance.scrape_engine.application.port.in.ExtractKidDataUseCase;
import it.datafinance.scrape_engine.application.port.in.RejectedProduct;
import it.datafinance.scrape_engine.application.port.in.RejectionReason;
import it.datafinance.scrape_engine.application.port.in.ScrapeSubmission;
import it.datafinance.scrape_engine.application.port.out.KidDownload;
import it.datafinance.scrape_engine.application.port.out.KidDownloader;
import it.datafinance.scrape_engine.application.port.out.ProductRepository;
import it.datafinance.scrape_engine.application.port.out.ProductStaging;
import it.datafinance.scrape_engine.application.port.out.ScrapeRunQueue;
import it.datafinance.scrape_engine.domain.model.CatalogProduct;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.KidExtraction;
import it.datafinance.scrape_engine.domain.model.KidExtractionStatus;
import it.datafinance.scrape_engine.domain.model.Product;
import it.datafinance.scrape_engine.domain.model.ProductEvent;
import it.datafinance.scrape_engine.domain.model.ProductScrape;
import it.datafinance.scrape_engine.domain.model.ProductScrapeStatus;
import it.datafinance.scrape_engine.domain.model.ScrapedFile;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProductScrapeServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");
  private static final String A = "LU3059551591";
  private static final String B = "LU1111111118";

  @Mock private KidDownloader downloader;
  @Mock private ExtractKidDataUseCase extractKidData;
  @Mock private ProductRepository products;
  @Mock private ProductStaging staging;
  @Mock private ScrapeRunQueue queue;

  private ProductScrapeService service;

  @BeforeEach
  void setUp() throws Exception {
    given(downloader.issuer()).willReturn(Issuer.UNICREDIT);
    given(downloader.download(any())).willReturn(new KidDownload.Failed("default"));
    service =
        new ProductScrapeService(
            List.of(downloader),
            extractKidData,
            products,
            staging,
            queue,
            Clock.fixed(NOW, ZoneOffset.UTC));
    willAnswer(
            invocation -> {
              invocation.<Runnable>getArgument(1).run();
              return null;
            })
        .given(queue)
        .enqueue(anyString(), any());
  }

  private static Product product(String isin) {
    return new Product(
        Issuer.UNICREDIT, isin, "Fund " + isin, URI.create("https://k/" + isin), null);
  }

  private static CatalogProduct catalog(String isin, boolean active) {
    return new CatalogProduct(product(isin), active, NOW, NOW, "r", null, NOW);
  }

  private static KidExtraction extraction(KidExtractionStatus status) {
    return new KidExtraction(
        "ex1",
        Issuer.UNICREDIT,
        "f.pdf",
        "Fund",
        A,
        status,
        null,
        status == KidExtractionStatus.REFUSED ? "no" : null,
        status == KidExtractionStatus.FAILED ? "boom" : null,
        1,
        "m",
        null,
        null,
        NOW);
  }

  private static KidExtraction success() {
    return new KidExtraction(
        "ex1",
        Issuer.UNICREDIT,
        "f.pdf",
        "Fund",
        A,
        KidExtractionStatus.SUCCESS,
        new it.datafinance.scrape_engine.domain.model.KidData(
            "Fund",
            java.time.LocalDate.of(2026, 1, 1),
            A,
            3,
            5,
            java.math.BigDecimal.ZERO,
            java.math.BigDecimal.ZERO,
            java.math.BigDecimal.ONE,
            java.math.BigDecimal.ONE),
        null,
        null,
        1,
        "m",
        null,
        null,
        NOW);
  }

  private List<ProductScrape> scrapes(int expected) {
    ArgumentCaptor<List<ProductEvent>> captor = ArgumentCaptor.captor();
    verify(staging, org.mockito.Mockito.times(expected)).append(captor.capture());
    return captor.getAllValues().stream()
        .map(events -> ((ProductEvent.Scraped) events.getFirst()).scrape())
        .toList();
  }

  private void scrapeOne(KidDownload download, KidExtraction extraction) throws Exception {
    given(products.findByIssuerAndIsins(any(), any())).willReturn(List.of(catalog(A, true)));
    given(downloader.download(any())).willReturn(download);
    if (extraction != null) {
      given(extractKidData.extract(any(), anyString(), anyString(), anyString(), any()))
          .willReturn(extraction);
    }
    service.submit(Issuer.UNICREDIT, List.of(A));
  }

  private static KidDownload.Downloaded downloaded() {
    return new KidDownload.Downloaded(new ScrapedFile("f.pdf", new byte[] {1}));
  }

  @Test
  void should_rejectInvalidDuplicateUnknownAndInactive_when_submitting() {
    given(products.findByIssuerAndIsins(any(), any()))
        .willReturn(List.of(catalog(A, true), catalog(B, false)));

    ScrapeSubmission submission =
        service.submit(Issuer.UNICREDIT, List.of(A, "bad", A, B, "LU2222222229"));

    assertSoftly(softly -> {
      softly.assertThat(submission.accepted()).containsExactly(A);
      softly
          .assertThat(submission.rejected())
          .containsExactlyInAnyOrder(
              new RejectedProduct("bad", RejectionReason.INVALID_ISIN),
              new RejectedProduct(A, RejectionReason.DUPLICATE),
              new RejectedProduct(B, RejectionReason.INACTIVE_PRODUCT),
              new RejectedProduct("LU2222222229", RejectionReason.UNKNOWN_PRODUCT));
    });
  }

  @Test
  void should_normalizeIsins_when_submitting() {
    given(products.findByIssuerAndIsins(any(), any())).willReturn(List.of(catalog(A, true)));

    ScrapeSubmission submission = service.submit(Issuer.UNICREDIT, List.of(" lu3059551591 "));

    assertSoftly(softly -> softly.assertThat(submission.accepted()).containsExactly(A));
  }

  @Test
  void should_notQueueRun_when_noIsinIsAccepted() {
    given(products.findByIssuerAndIsins(any(), any())).willReturn(List.of());

    ScrapeSubmission submission = service.submit(Issuer.UNICREDIT, List.of(A));

    assertSoftly(softly -> softly.assertThat(submission.runId()).isNull());
    verify(queue, never()).enqueue(anyString(), any());
  }

  @Test
  void should_throwIssuerNotSupported_when_noDownloaderIsRegistered() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> service.submit(Issuer.EURIZON, List.of(A)))
            .isInstanceOf(IssuerNotSupportedException.class));
  }

  @Test
  void should_propagateQueueFull_when_queueRejects() {
    given(products.findByIssuerAndIsins(any(), any())).willReturn(List.of(catalog(A, true)));
    willThrow(new ScrapeQueueFullException("full")).given(queue).enqueue(anyString(), any());

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> service.submit(Issuer.UNICREDIT, List.of(A)))
            .isInstanceOf(ScrapeQueueFullException.class));
  }

  @Test
  void should_emitSuccessWithExtractionId_when_extractionSucceeds() throws Exception {
    scrapeOne(downloaded(), success());

    ProductScrape scrape = scrapes(1).getFirst();
    assertSoftly(softly -> {
      softly.assertThat(scrape.status()).isEqualTo(ProductScrapeStatus.SUCCESS);
      softly.assertThat(scrape.extractionId()).isEqualTo("ex1");
      softly.assertThat(scrape.scrapedAt()).isEqualTo(NOW);
    });
  }

  @Test
  void should_emitRefusedWithRefusal_when_modelRefuses() throws Exception {
    scrapeOne(downloaded(), extraction(KidExtractionStatus.REFUSED));

    ProductScrape scrape = scrapes(1).getFirst();
    assertSoftly(softly -> {
      softly.assertThat(scrape.status()).isEqualTo(ProductScrapeStatus.REFUSED);
      softly.assertThat(scrape.errorMessage()).isEqualTo("no");
    });
  }

  @Test
  void should_emitExtractionFailed_when_extractionFails() throws Exception {
    scrapeOne(downloaded(), extraction(KidExtractionStatus.FAILED));

    ProductScrape scrape = scrapes(1).getFirst();
    assertSoftly(softly -> {
      softly.assertThat(scrape.status()).isEqualTo(ProductScrapeStatus.EXTRACTION_FAILED);
      softly.assertThat(scrape.errorMessage()).isEqualTo("boom");
      softly.assertThat(scrape.extractionId()).isEqualTo("ex1");
    });
  }

  @Test
  void should_emitExtractionFailed_when_extractionCannotBeStored() throws Exception {
    given(products.findByIssuerAndIsins(any(), any())).willReturn(List.of(catalog(A, true)));
    given(downloader.download(any())).willReturn(downloaded());
    given(extractKidData.extract(any(), anyString(), anyString(), anyString(), any()))
        .willThrow(new IllegalStateException("db"));

    service.submit(Issuer.UNICREDIT, List.of(A));

    ProductScrape scrape = scrapes(1).getFirst();
    assertSoftly(softly -> {
      softly.assertThat(scrape.status()).isEqualTo(ProductScrapeStatus.EXTRACTION_FAILED);
      softly.assertThat(scrape.errorMessage()).contains("could not be stored");
      softly.assertThat(scrape.extractionId()).isNull();
    });
  }

  @Test
  void should_emitDownloadFailedWithReason_when_downloadFails() throws Exception {
    scrapeOne(new KidDownload.Failed("not there"), null);

    ProductScrape scrape = scrapes(1).getFirst();
    assertSoftly(softly -> {
      softly.assertThat(scrape.status()).isEqualTo(ProductScrapeStatus.DOWNLOAD_FAILED);
      softly.assertThat(scrape.errorMessage()).isEqualTo("not there");
    });
  }

  @Test
  void should_emitDownloadFailed_when_downloadThrowsUnexpectedly() throws Exception {
    given(products.findByIssuerAndIsins(any(), any())).willReturn(List.of(catalog(A, true)));
    given(downloader.download(any())).willThrow(new IllegalStateException("weird"));

    service.submit(Issuer.UNICREDIT, List.of(A));

    assertSoftly(softly ->
        softly
            .assertThat(scrapes(1).getFirst().status())
            .isEqualTo(ProductScrapeStatus.DOWNLOAD_FAILED));
  }

  @Test
  void should_emitAccessDeniedForCurrentAndRemaining_when_accessIsDenied() throws Exception {
    given(products.findByIssuerAndIsins(any(), any()))
        .willReturn(List.of(catalog(A, true), catalog(B, true)));
    given(downloader.download(any()))
        .willThrow(new IssuerSiteAccessDeniedException("denied", new RuntimeException()));

    service.submit(Issuer.UNICREDIT, List.of(A, B));

    List<ProductScrape> result = scrapes(2);
    assertSoftly(softly -> {
      softly
          .assertThat(result)
          .extracting(ProductScrape::status)
          .containsOnly(ProductScrapeStatus.ACCESS_DENIED);
      softly.assertThat(result.get(0).errorMessage()).isEqualTo("denied");
      softly.assertThat(result.get(1).errorMessage()).startsWith("Not attempted");
    });
  }

  @Test
  void should_stopAndKeepInterruptFlag_when_interrupted() throws Exception {
    given(products.findByIssuerAndIsins(any(), any())).willReturn(List.of(catalog(A, true)));
    given(downloader.download(any())).willThrow(new InterruptedException());

    try {
      service.submit(Issuer.UNICREDIT, List.of(A));

      assertSoftly(softly -> softly.assertThat(Thread.currentThread().isInterrupted()).isTrue());
    } finally {
      Thread.interrupted();
    }
    verify(staging, never()).append(any());
  }

  @Test
  void should_continueWithNextProduct_when_stagingCannotBeWritten() throws Exception {
    given(products.findByIssuerAndIsins(any(), any()))
        .willReturn(List.of(catalog(A, true), catalog(B, true)));
    given(downloader.download(any())).willReturn(new KidDownload.Failed("x"));
    willThrow(new IllegalStateException("db")).given(staging).append(any());

    service.submit(Issuer.UNICREDIT, List.of(A, B));

    verify(staging, org.mockito.Mockito.times(2)).append(any());
  }

  @Test
  void should_extractWithCatalogNameAndIsin_when_kidIsDownloaded() throws Exception {
    scrapeOne(downloaded(), success());

    verify(extractKidData, atLeastOnce())
        .extract(Issuer.UNICREDIT, "Fund " + A, A, "f.pdf", new byte[] {1});
  }
}
