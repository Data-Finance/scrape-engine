package it.datafinance.scrape_engine.domain.model;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * A product as kept in the catalog.
 *
 * @param active whether the issuer still lists it
 * @param lastListedAt when a sync last found it in the listing
 * @param lastScrape the outcome of its latest scrape, {@code null} when never scraped
 * @param updatedAt time of the latest event applied to it
 */
public record CatalogProduct(
    Product product,
    boolean active,
    Instant firstSeenAt,
    Instant lastListedAt,
    String lastListedRunId,
    @Nullable ProductScrape lastScrape,
    Instant updatedAt) {}
