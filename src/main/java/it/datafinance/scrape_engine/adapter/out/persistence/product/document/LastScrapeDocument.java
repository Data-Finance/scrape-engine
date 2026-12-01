package it.datafinance.scrape_engine.adapter.out.persistence.product.document;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** The latest scrape of a product, embedded in {@link ProductDocument}. */
public record LastScrapeDocument(
    String status,
    @Nullable String errorMessage,
    @Nullable String extractionId,
    String runId,
    Instant scrapedAt) {}
