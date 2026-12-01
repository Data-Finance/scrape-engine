package it.datafinance.scrape_engine.domain.model;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.net.URI;
import org.junit.jupiter.api.Test;

class ProductTest {

  private static final URI URL = URI.create("https://k/a.pdf");

  @Test
  void should_reject_when_isinIsInvalid() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> new Product(Issuer.UNICREDIT, "nope", "Fund", URL, null))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("ISIN"));
  }

  @Test
  void should_reject_when_nameIsBlank() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> new Product(Issuer.UNICREDIT, "LU3059551591", " ", URL, null))
            .isInstanceOf(IllegalArgumentException.class));
  }

  @Test
  void should_reject_when_kidUrlIsNull() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(
                () -> new Product(Issuer.UNICREDIT, "LU3059551591", "Fund", null, null))
            .isInstanceOf(IllegalArgumentException.class));
  }

  @Test
  void should_create_when_sourceIdIsNull() {
    Product product = new Product(Issuer.UNICREDIT, "LU3059551591", "Fund", URL, null);

    assertSoftly(softly -> softly.assertThat(product.sourceId()).isNull());
  }
}
