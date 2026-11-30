package it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.document;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Mongo representation of an extraction prompt. The issuer is stored as its name. The collection
 * has a strict {@code $jsonSchema} validator (see {@code
 * scripts/mongo/init-extraction-prompts.js}), so the temperature is a {@code Double} and absent
 * optional values are omitted rather than written.
 */
@Document("extraction_prompts")
public record ExtractionPromptDocument(
    @Id @Nullable String id,
    String issuer,
    int version,
    boolean active,
    String model,
    @Nullable String reasoningEffort,
    @Nullable Double temperature,
    @Nullable Integer maxOutputTokens,
    String systemPrompt,
    String userPrompt,
    int maxPages,
    @Nullable String notes,
    Instant createdAt,
    @Nullable Instant updatedAt) {}
