package it.datafinance.scrape_engine.adapter.out.scraper.unicredit.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.jspecify.annotations.Nullable;

/** One product of the UniCredit quick search. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UniCreditProductDto(
    @Nullable Long id, @Nullable String name, @Nullable String isin, @Nullable Boolean fund) {}
