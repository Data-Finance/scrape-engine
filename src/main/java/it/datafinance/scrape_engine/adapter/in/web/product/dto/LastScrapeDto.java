package it.datafinance.scrape_engine.adapter.in.web.product.dto;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record LastScrapeDto(
    String status,
    @Nullable String errorMessage,
    @Nullable String extractionId,
    String runId,
    Instant scrapedAt) {}
