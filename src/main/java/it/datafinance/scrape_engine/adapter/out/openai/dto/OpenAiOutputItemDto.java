package it.datafinance.scrape_engine.adapter.out.openai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OpenAiOutputItemDto(
    String type,
    @Nullable String role,
    @Nullable String phase,
    @Nullable List<OpenAiOutputContentDto> content) {}
