package it.datafinance.scrape_engine.adapter.out.openai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OpenAiResponseDto(
    String id,
    String status,
    @Nullable String model,
    @Nullable List<OpenAiOutputItemDto> output,
    @Nullable OpenAiUsageDto usage,
    @JsonProperty("incomplete_details") @Nullable OpenAiIncompleteDetailsDto incompleteDetails,
    @Nullable OpenAiErrorDto error) {}
