package it.datafinance.scrape_engine.adapter.out.scraper.unicredit.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** The quick search answer: only the products are read, not the underlyings or suggestions. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UniCreditQuickSearchResponseDto(
    @Nullable List<UniCreditProductDto> quickSearchProductsResults) {}
