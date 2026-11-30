package it.datafinance.scrape_engine.domain.model;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class KidDataTest {

  private static KidData kid(String fundName, int sri, int holdingPeriod, BigDecimal entryCost) {
    return new KidData(
        fundName,
        LocalDate.parse("2026-02-14"),
        "IT0005506610",
        sri,
        holdingPeriod,
        entryCost,
        BigDecimal.ZERO,
        new BigDecimal("1.52"),
        new BigDecimal("0.1"));
  }

  @Test
  void should_createKidData_when_valuesAreValid() {
    KidData data = kid("Eurizon Investo Smart 10", 3, 5, BigDecimal.ZERO);

    assertSoftly(softly -> {
      softly.assertThat(data.fundName()).isEqualTo("Eurizon Investo Smart 10");
      softly.assertThat(data.summaryRiskIndicator()).isEqualTo(3);
      softly.assertThat(data.recommendedHoldingPeriodYears()).isEqualTo(5);
    });
  }

  @Test
  void should_reject_when_riskIndicatorIsOutOfRange() {
    assertSoftly(softly -> {
      softly
          .assertThatThrownBy(() -> kid("Fund", 0, 5, BigDecimal.ZERO))
          .isInstanceOf(IllegalArgumentException.class);
      softly
          .assertThatThrownBy(() -> kid("Fund", 8, 5, BigDecimal.ZERO))
          .isInstanceOf(IllegalArgumentException.class);
    });
  }

  @Test
  void should_reject_when_fundNameIsBlank() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> kid(" ", 3, 5, BigDecimal.ZERO))
            .isInstanceOf(IllegalArgumentException.class));
  }

  @Test
  void should_reject_when_holdingPeriodIsNegative() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> kid("Fund", 3, -1, BigDecimal.ZERO))
            .isInstanceOf(IllegalArgumentException.class));
  }

  @Test
  void should_reject_when_aPercentageIsNull() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> kid("Fund", 3, 5, null))
            .isInstanceOf(IllegalArgumentException.class));
  }
}
