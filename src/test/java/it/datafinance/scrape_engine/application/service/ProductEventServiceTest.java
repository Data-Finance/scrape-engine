package it.datafinance.scrape_engine.application.service;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import it.datafinance.scrape_engine.application.port.out.ProductRepository;
import it.datafinance.scrape_engine.application.settings.ProductCatalogSettings;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.Product;
import it.datafinance.scrape_engine.domain.model.ProductEvent;
import it.datafinance.scrape_engine.domain.model.ProductScrape;
import it.datafinance.scrape_engine.domain.model.ProductScrapeStatus;
import java.net.URI;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProductEventServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");
  private static final Product PRODUCT =
      new Product(Issuer.UNICREDIT, "LU3059551591", "Fund", URI.create("https://k"), null);

  @Mock private ProductRepository products;

  private ProductEventService service() {
    return new ProductEventService(products, new ProductCatalogSettings(0.5));
  }

  @Test
  void should_markListed_when_eventIsListed() {
    service().apply(new ProductEvent.Listed(PRODUCT, "run", NOW));

    verify(products).markListed(PRODUCT, "run", NOW);
  }

  @Test
  void should_recordScrape_when_eventIsScraped() {
    ProductScrape scrape = new ProductScrape("run", ProductScrapeStatus.SUCCESS, null, null, NOW);
    given(products.recordScrape(Issuer.UNICREDIT, "LU3059551591", scrape)).willReturn(true);

    service().apply(new ProductEvent.Scraped(Issuer.UNICREDIT, "LU3059551591", scrape));

    verify(products).recordScrape(Issuer.UNICREDIT, "LU3059551591", scrape);
  }

  @Test
  void should_notThrow_when_scrapedProductIsUnknown() {
    ProductScrape scrape = new ProductScrape("run", ProductScrapeStatus.SUCCESS, null, null, NOW);
    given(products.recordScrape(Issuer.UNICREDIT, "LU3059551591", scrape)).willReturn(false);

    assertSoftly(softly ->
        softly
            .assertThatCode(() ->
                service().apply(new ProductEvent.Scraped(Issuer.UNICREDIT, "LU3059551591", scrape)))
            .doesNotThrowAnyException());
  }

  @Test
  void should_deactivateNotListedSinceListingTime_when_listingIsCompleted() {
    given(products.countActiveListedBefore(Issuer.UNICREDIT, NOW)).willReturn(2L);
    given(products.countActive(Issuer.UNICREDIT)).willReturn(10L);

    service().apply(new ProductEvent.ListingCompleted(Issuer.UNICREDIT, "run", NOW));

    verify(products).deactivateListedBefore(Issuer.UNICREDIT, NOW);
  }

  @Test
  void should_deactivateNothing_when_shareExceedsLimit() {
    given(products.countActiveListedBefore(Issuer.UNICREDIT, NOW)).willReturn(6L);
    given(products.countActive(Issuer.UNICREDIT)).willReturn(10L);

    service().apply(new ProductEvent.ListingCompleted(Issuer.UNICREDIT, "run", NOW));

    verify(products, never()).deactivateListedBefore(Issuer.UNICREDIT, NOW);
  }

  @Test
  void should_deactivate_when_shareEqualsLimit() {
    given(products.countActiveListedBefore(Issuer.UNICREDIT, NOW)).willReturn(5L);
    given(products.countActive(Issuer.UNICREDIT)).willReturn(10L);

    service().apply(new ProductEvent.ListingCompleted(Issuer.UNICREDIT, "run", NOW));

    verify(products).deactivateListedBefore(Issuer.UNICREDIT, NOW);
  }

  @Test
  void should_notDeactivate_when_nothingIsStale() {
    given(products.countActiveListedBefore(Issuer.UNICREDIT, NOW)).willReturn(0L);

    service().apply(new ProductEvent.ListingCompleted(Issuer.UNICREDIT, "run", NOW));

    verify(products, never()).deactivateListedBefore(Issuer.UNICREDIT, NOW);
  }

  @Test
  void should_propagate_when_repositoryFails() {
    willThrow(new IllegalStateException("db")).given(products).markListed(PRODUCT, "run", NOW);

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> service().apply(new ProductEvent.Listed(PRODUCT, "run", NOW)))
            .isInstanceOf(IllegalStateException.class));
  }
}
