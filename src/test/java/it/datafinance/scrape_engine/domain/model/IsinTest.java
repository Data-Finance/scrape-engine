package it.datafinance.scrape_engine.domain.model;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import org.junit.jupiter.api.Test;

class IsinTest {

  @Test
  void should_findIsin_when_itIsEmbeddedInText() {
    assertSoftly(softly -> {
      softly.assertThat(Isin.find("55_11788-1_IT0005506610.pdf")).contains("IT0005506610");
      softly.assertThat(Isin.find("EU_PRIIP_KID_it_it_LU3059551591.pdf")).contains("LU3059551591");
    });
  }

  @Test
  void should_findNothing_when_textHasNoIsin() {
    assertSoftly(softly -> {
      softly.assertThat(Isin.find("document.pdf")).isEmpty();
      softly.assertThat(Isin.find("XIT0005506610X")).isEmpty();
    });
  }

  @Test
  void should_acceptOnlyWholeIsins_when_validating() {
    assertSoftly(softly -> {
      softly.assertThat(Isin.isValid("LU3059551591")).isTrue();
      softly.assertThat(Isin.isValid("")).isFalse();
      softly.assertThat(Isin.isValid("LU305955159")).isFalse();
      softly.assertThat(Isin.isValid("lu3059551591")).isFalse();
      softly.assertThat(Isin.isValid("a LU3059551591")).isFalse();
    });
  }

  @Test
  void should_trimAndUpperCase_when_normalizing() {
    assertSoftly(
        softly -> softly.assertThat(Isin.normalize(" lu3059551591 ")).isEqualTo("LU3059551591"));
  }
}
