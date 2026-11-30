package it.datafinance.scrape_engine.domain.model;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.math.BigDecimal;
import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class KidExtractionTest {

  private static final KidData DATA =
      new KidData(
          "Fund",
          null,
          null,
          3,
          5,
          BigDecimal.ZERO,
          BigDecimal.ZERO,
          BigDecimal.ONE,
          BigDecimal.ONE);

  private static KidExtraction extraction(
      KidExtractionStatus status,
      @Nullable KidData data,
      @Nullable String refusal,
      @Nullable String error) {
    return extraction(Issuer.EURIZON, status, data, refusal, error);
  }

  private static KidExtraction extraction(
      @Nullable Issuer issuer,
      KidExtractionStatus status,
      @Nullable KidData data,
      @Nullable String refusal,
      @Nullable String error) {
    return new KidExtraction(
        null,
        issuer,
        "f.pdf",
        "Fund",
        "IT0005506610",
        status,
        data,
        refusal,
        error,
        1,
        null,
        null,
        null,
        Instant.EPOCH);
  }

  @Test
  void should_reject_when_successHasNoData() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> extraction(KidExtractionStatus.SUCCESS, null, null, null))
            .isInstanceOf(IllegalArgumentException.class));
  }

  @Test
  void should_reject_when_refusedHasNoRefusal() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> extraction(KidExtractionStatus.REFUSED, null, null, null))
            .isInstanceOf(IllegalArgumentException.class));
  }

  @Test
  void should_reject_when_failedHasNoErrorMessage() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> extraction(KidExtractionStatus.FAILED, null, null, null))
            .isInstanceOf(IllegalArgumentException.class));
  }

  @Test
  void should_create_when_failedHasErrorMessage() {
    KidExtraction failed = extraction(KidExtractionStatus.FAILED, null, null, "boom");

    assertSoftly(softly -> softly.assertThat(failed.errorMessage()).isEqualTo("boom"));
  }

  @Test
  void should_throwIllegalArgument_when_issuerIsNull() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(
                () -> extraction(null, KidExtractionStatus.FAILED, null, null, "boom"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("issuer"));
  }

  @Test
  void should_create_when_successHasData() {
    KidExtraction success = extraction(KidExtractionStatus.SUCCESS, DATA, null, null);

    assertSoftly(softly -> softly.assertThat(success.data()).isEqualTo(DATA));
  }
}
