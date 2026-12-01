package it.datafinance.scrape_engine.application.service;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.BDDMockito.given;

import it.datafinance.scrape_engine.application.port.out.ProductRepository;
import it.datafinance.scrape_engine.domain.model.CatalogProduct;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.Product;
import java.net.URI;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProductLookupServiceTest {

  @Mock private ProductRepository products;

  @Test
  void should_returnProduct_when_found() {
    Instant now = Instant.parse("2026-12-01T09:00:00Z");
    CatalogProduct found =
        new CatalogProduct(
            new Product(Issuer.UNICREDIT, "LU3059551591", "Fund", URI.create("https://k"), null),
            true,
            now,
            now,
            "run",
            null,
            now);
    given(products.find(Issuer.UNICREDIT, "LU3059551591")).willReturn(Optional.of(found));

    Optional<CatalogProduct> result =
        new ProductLookupService(products).find(Issuer.UNICREDIT, " lu3059551591 ");

    assertSoftly(softly -> softly.assertThat(result).contains(found));
  }
}
