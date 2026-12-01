package it.datafinance.scrape_engine.adapter.in.web.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ScrapeProductsRequestDto(
    @NotNull @Size(min = 1, max = 100) List<@NotBlank String> isins) {}
