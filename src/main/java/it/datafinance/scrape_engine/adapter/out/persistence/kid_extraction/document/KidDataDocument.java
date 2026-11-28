package it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction.document;

import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** The validity date is stored as an ISO-8601 string, the percentages as Decimal128. */
public record KidDataDocument(
    String fundName,
    @Nullable String validityDate,
    @Nullable String isin,
    int summaryRiskIndicator,
    int recommendedHoldingPeriodYears,
    @Field(targetType = FieldType.DECIMAL128) BigDecimal entryCostPct,
    @Field(targetType = FieldType.DECIMAL128) BigDecimal exitCostBeforePeriodPct,
    @Field(targetType = FieldType.DECIMAL128) BigDecimal ongoingManagementCostsPct,
    @Field(targetType = FieldType.DECIMAL128) BigDecimal transactionCostsPct) {}
