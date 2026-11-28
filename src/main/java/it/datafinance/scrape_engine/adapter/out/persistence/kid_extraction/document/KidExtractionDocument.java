package it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction.document;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** Mongo representation of a KID extraction. The status is stored as its name. */
@Document("kid_extractions")
public record KidExtractionDocument(
    @Id @Nullable String id,
    String fileName,
    String productName,
    String scrapedIsin,
    String status,
    @Nullable KidDataDocument data,
    @Nullable String refusal,
    @Nullable String errorMessage,
    @Nullable String model,
    @Nullable String responseId,
    @Nullable TokenUsageDocument usage,
    Instant extractedAt) {}
