package it.datafinance.scrape_engine.adapter.out.scraper.unicredit.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.jspecify.annotations.Nullable;

/** One document of the downloads of a UniCredit product. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UniCreditDownloadDto(
    @Nullable String title, @Nullable String link, @Nullable String trackingAction) {}
