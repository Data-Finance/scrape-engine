package it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction.mapper;

import it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction.document.KidDataDocument;
import it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction.document.KidExtractionDocument;
import it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction.document.TokenUsageDocument;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.KidData;
import it.datafinance.scrape_engine.domain.model.KidExtraction;
import it.datafinance.scrape_engine.domain.model.KidExtractionStatus;
import it.datafinance.scrape_engine.domain.model.TokenUsage;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
public class KidExtractionDocumentMapper {

  public KidExtractionDocument toDocument(KidExtraction extraction) {
    return new KidExtractionDocument(
        extraction.id(),
        extraction.issuer().name(),
        extraction.fileName(),
        extraction.productName(),
        extraction.scrapedIsin(),
        extraction.status().name(),
        toDocument(extraction.data()),
        extraction.refusal(),
        extraction.errorMessage(),
        extraction.promptVersion(),
        extraction.model(),
        extraction.responseId(),
        toDocument(extraction.usage()),
        extraction.extractedAt());
  }

  public KidExtraction toDomain(KidExtractionDocument document) {
    return new KidExtraction(
        document.id(),
        // Records stored before multi-issuer support are all Eurizon
        document.issuer() == null ? Issuer.EURIZON : Issuer.valueOf(document.issuer()),
        document.fileName(),
        document.productName(),
        document.scrapedIsin(),
        KidExtractionStatus.valueOf(document.status()),
        toDomain(document.data()),
        document.refusal(),
        document.errorMessage(),
        document.promptVersion(),
        document.model(),
        document.responseId(),
        toDomain(document.usage()),
        document.extractedAt());
  }

  private @Nullable KidDataDocument toDocument(@Nullable KidData data) {
    if (data == null) {
      return null;
    }
    LocalDate date = data.validityDate();
    return new KidDataDocument(
        data.fundName(),
        date == null ? null : date.toString(),
        data.isin(),
        data.summaryRiskIndicator(),
        data.recommendedHoldingPeriodYears(),
        data.entryCostPct(),
        data.exitCostBeforePeriodPct(),
        data.ongoingManagementCostsPct(),
        data.transactionCostsPct());
  }

  private @Nullable KidData toDomain(@Nullable KidDataDocument data) {
    if (data == null) {
      return null;
    }
    String date = data.validityDate();
    return new KidData(
        data.fundName(),
        date == null ? null : LocalDate.parse(date),
        data.isin(),
        data.summaryRiskIndicator(),
        data.recommendedHoldingPeriodYears(),
        data.entryCostPct(),
        data.exitCostBeforePeriodPct(),
        data.ongoingManagementCostsPct(),
        data.transactionCostsPct());
  }

  private @Nullable TokenUsageDocument toDocument(@Nullable TokenUsage usage) {
    return usage == null
        ? null
        : new TokenUsageDocument(usage.inputTokens(), usage.outputTokens(), usage.totalTokens());
  }

  private @Nullable TokenUsage toDomain(@Nullable TokenUsageDocument usage) {
    return usage == null
        ? null
        : new TokenUsage(usage.inputTokens(), usage.outputTokens(), usage.totalTokens());
  }
}
