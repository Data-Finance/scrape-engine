package it.datafinance.scrape_engine.adapter.in.web.product.dto;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record ProductDto(
    String issuer,
    String isin,
    String name,
    String kidUrl,
    @Nullable String sourceId,
    boolean active,
    Instant firstSeenAt,
    Instant lastListedAt,
    Instant updatedAt,
    @Nullable LastScrapeDto lastScrape) {}
