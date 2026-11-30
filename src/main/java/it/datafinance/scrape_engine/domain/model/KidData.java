package it.datafinance.scrape_engine.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/** The figures extracted from a Key Information Document (KID). Percentages are plain numbers. */
public record KidData(
    String fundName,
    @Nullable LocalDate validityDate,
    @Nullable String isin,
    int summaryRiskIndicator,
    int recommendedHoldingPeriodYears,
    BigDecimal entryCostPct,
    BigDecimal exitCostBeforePeriodPct,
    BigDecimal ongoingManagementCostsPct,
    BigDecimal transactionCostsPct) {

  public KidData {
    if (fundName == null || fundName.isBlank()) {
      throw new IllegalArgumentException("fundName must not be blank");
    }
    if (summaryRiskIndicator < 1 || summaryRiskIndicator > 7) {
      throw new IllegalArgumentException(
          "summaryRiskIndicator must be between 1 and 7: " + summaryRiskIndicator);
    }
    if (recommendedHoldingPeriodYears < 0) {
      throw new IllegalArgumentException(
          "recommendedHoldingPeriodYears must not be negative: " + recommendedHoldingPeriodYears);
    }
    requirePresent(entryCostPct, "entryCostPct");
    requirePresent(exitCostBeforePeriodPct, "exitCostBeforePeriodPct");
    requirePresent(ongoingManagementCostsPct, "ongoingManagementCostsPct");
    requirePresent(transactionCostsPct, "transactionCostsPct");
  }

  private static void requirePresent(@Nullable BigDecimal value, String name) {
    if (value == null) {
      throw new IllegalArgumentException(name + " must not be null");
    }
  }
}
