package it.datafinance.scrape_engine.application.service;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import it.datafinance.scrape_engine.application.exception.IssuerNotSupportedException;
import it.datafinance.scrape_engine.application.exception.IssuerSiteAccessDeniedException;
import it.datafinance.scrape_engine.application.exception.IssuerSiteUnavailableException;
import it.datafinance.scrape_engine.application.port.out.ProductListProvider;
import it.datafinance.scrape_engine.application.port.out.ProductStaging;
import it.datafinance.scrape_engine.application.port.out.ScrapeRunQueue;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.Product;
import it.datafinance.scrape_engine.domain.model.ProductEvent;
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
class ProductSyncServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");

  @Mock private ProductListProvider provider;
  @Mock private ProductStaging staging;
  @Mock private ScrapeRunQueue queue;

  private ProductSyncService service;

  @BeforeEach
  void setUp() {
    given(provider.issuer()).willReturn(Issuer.UNICREDIT);
    service =
        new ProductSyncService(List.of(provider), staging, queue, Clock.fixed(NOW, ZoneOffset.UTC));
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

  @SuppressWarnings("unchecked")
  private List<ProductEvent> staged() {
    ArgumentCaptor<List<ProductEvent>> captor = ArgumentCaptor.forClass(List.class);
    verify(staging).append(captor.capture());
    return captor.getValue();
  }

  @Test
  void should_queueSyncAndReturnRunId_when_issuerIsSupported() throws Exception {
    given(provider.listProducts()).willReturn(List.of(product("LU3059551591")));

    String runId = service.submit(Issuer.UNICREDIT);

    assertSoftly(softly -> {
      softly.assertThat(runId).isNotBlank();
      softly.assertThat(staged()).first().extracting(ProductEvent::runId).isEqualTo(runId);
    });
  }

  @Test
  void should_throwIssuerNotSupported_when_noProviderIsRegistered() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> service.submit(Issuer.EURIZON))
            .isInstanceOf(IssuerNotSupportedException.class));
  }

  @Test
  void should_appendListedThenListingCompletedWithSameRunAndTime_when_listingIsNotEmpty()
      throws Exception {
    given(provider.listProducts())
        .willReturn(List.of(product("LU3059551591"), product("LU1111111118")));

    service.submit(Issuer.UNICREDIT);

    List<ProductEvent> events = staged();
    assertSoftly(softly -> {
      softly.assertThat(events).hasSize(3);
      softly.assertThat(events.get(0)).isInstanceOf(ProductEvent.Listed.class);
      softly.assertThat(events.get(1)).isInstanceOf(ProductEvent.Listed.class);
      softly.assertThat(events.get(2)).isInstanceOf(ProductEvent.ListingCompleted.class);
      softly.assertThat(events).extracting(ProductEvent::occurredAt).containsOnly(NOW);
      softly.assertThat(events).extracting(ProductEvent::runId).containsOnly(events.get(0).runId());
    });
  }

  @Test
  void should_appendNoEvents_when_listingIsEmpty() throws Exception {
    given(provider.listProducts()).willReturn(List.of());

    service.submit(Issuer.UNICREDIT);

    verify(staging).append(List.of());
  }

  @Test
  void should_keepFirstProduct_when_isinIsListedTwice() throws Exception {
    Product first = product("LU3059551591");
    given(provider.listProducts())
        .willReturn(
            List.of(
                first,
                new Product(
                    Issuer.UNICREDIT, "LU3059551591", "Other", URI.create("https://o"), null)));

    service.submit(Issuer.UNICREDIT);

    assertSoftly(softly -> {
      softly.assertThat(staged()).hasSize(2);
      softly
          .assertThat(staged().getFirst())
          .isInstanceOfSatisfying(
              ProductEvent.Listed.class, e -> softly.assertThat(e.product()).isEqualTo(first));
    });
  }

  @Test
  void should_appendNothing_when_listIsDenied() throws Exception {
    given(provider.listProducts())
        .willThrow(new IssuerSiteAccessDeniedException("denied", new RuntimeException()));

    service.submit(Issuer.UNICREDIT);

    verify(staging, never()).append(any());
  }

  @Test
  void should_appendNothing_when_listIsUnavailable() throws Exception {
    given(provider.listProducts())
        .willThrow(new IssuerSiteUnavailableException("down", new RuntimeException()));

    service.submit(Issuer.UNICREDIT);

    verify(staging, never()).append(any());
  }

  @Test
  void should_keepInterruptFlag_when_listingIsInterrupted() throws Exception {
    given(provider.listProducts()).willThrow(new InterruptedException());

    try {
      service.submit(Issuer.UNICREDIT);

      assertSoftly(softly -> softly.assertThat(Thread.currentThread().isInterrupted()).isTrue());
    } finally {
      Thread.interrupted();
    }
    verify(staging, never()).append(any());
  }

  @Test
  void should_notThrow_when_stagingCannotBeWritten() throws Exception {
    given(provider.listProducts()).willReturn(List.of(product("LU3059551591")));
    willThrow(new IllegalStateException("db down")).given(staging).append(any());

    assertSoftly(softly ->
        softly.assertThatCode(() -> service.submit(Issuer.UNICREDIT)).doesNotThrowAnyException());
  }
}
