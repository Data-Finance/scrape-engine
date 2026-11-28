package it.datafinance.scrape_engine.adapter.out.openai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

/** The JSON the model returns, as described by {@code openai/kid-data-schema.json}. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OpenAiKidDataDto(
    @JsonProperty("fund_name") String fundName,
    @JsonProperty("validity_date") @Nullable String validityDate,
    @Nullable String isin,
    @JsonProperty("summary_risk_indicator") int summaryRiskIndicator,
    @JsonProperty("recommended_holding_period_years") int recommendedHoldingPeriodYears,
    @JsonProperty("entry_cost_pct") BigDecimal entryCostPct,
    @JsonProperty("exit_cost_before_period_pct") BigDecimal exitCostBeforePeriodPct,
    @JsonProperty("ongoing_management_costs_pct") BigDecimal ongoingManagementCostsPct,
    @JsonProperty("transaction_costs_pct") BigDecimal transactionCostsPct) {}
