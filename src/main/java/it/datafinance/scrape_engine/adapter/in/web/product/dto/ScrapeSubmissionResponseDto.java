package it.datafinance.scrape_engine.adapter.in.web.product.dto;

import java.util.List;
import org.jspecify.annotations.Nullable;

/** {@code runId} is null when no ISIN was accepted. */
public record ScrapeSubmissionResponseDto(
    @Nullable String runId, List<String> accepted, List<RejectedProductDto> rejected) {}
