package it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction.document;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Mongo representation of a KID extraction. The issuer and the status are stored as their names.
 * Records written before multi-issuer support have no issuer.
 */
@Document("kid_extractions")
public record KidExtractionDocument(
    @Id @Nullable String id,
    @Nullable String issuer,
    String fileName,
    String productName,
    String scrapedIsin,
    String status,
    @Nullable KidDataDocument data,
    @Nullable String refusal,
    @Nullable String errorMessage,
    @Nullable Integer promptVersion,
    @Nullable String model,
    @Nullable String responseId,
    @Nullable TokenUsageDocument usage,
    Instant extractedAt) {}
