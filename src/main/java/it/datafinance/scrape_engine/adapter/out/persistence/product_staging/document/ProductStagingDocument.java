package it.datafinance.scrape_engine.adapter.out.persistence.product_staging.document;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Mongo representation of a {@code ProductEvent}, inserted once and never changed. The change
 * stream adapter decodes these documents by field name, so a change here needs the same change
 * there. Documents expire after a while (TTL on {@code occurredAt}).
 *
 * @param type {@code LISTED}, {@code SCRAPED} or {@code LISTING_COMPLETED}
 */
@Document(ProductStagingDocument.COLLECTION)
public record ProductStagingDocument(
    @Id @Nullable String id,
    String type,
    String runId,
    String issuer,
    @Nullable String isin,
    @Nullable String name,
    @Nullable String kidUrl,
    @Nullable String sourceId,
    @Nullable String status,
    @Nullable String errorMessage,
    @Nullable String extractionId,
    Instant occurredAt) {

  public static final String COLLECTION = "product_staging";

  public static final String LISTED = "LISTED";
  public static final String SCRAPED = "SCRAPED";
  public static final String LISTING_COMPLETED = "LISTING_COMPLETED";
}
