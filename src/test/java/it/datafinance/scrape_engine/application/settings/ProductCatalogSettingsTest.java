package it.datafinance.scrape_engine.application.settings;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import org.junit.jupiter.api.Test;

class ProductCatalogSettingsTest {

  @Test
  void should_accept_when_shareIsBetweenZeroAndOne() {
    assertSoftly(softly -> {
      softly.assertThat(new ProductCatalogSettings(0).maxDeactivationShare()).isZero();
      softly.assertThat(new ProductCatalogSettings(0.5).maxDeactivationShare()).isEqualTo(0.5);
      softly.assertThat(new ProductCatalogSettings(1).maxDeactivationShare()).isEqualTo(1);
    });
  }

  @Test
  void should_reject_when_shareIsOutsideZeroAndOne() {
    assertSoftly(softly -> {
      softly
          .assertThatThrownBy(() -> new ProductCatalogSettings(-0.1))
          .isInstanceOf(IllegalArgumentException.class);
      softly
          .assertThatThrownBy(() -> new ProductCatalogSettings(1.1))
          .isInstanceOf(IllegalArgumentException.class);
    });
  }
}
