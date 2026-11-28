package it.datafinance.scrape_engine.adapter.out.openai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OpenAiErrorResponseDto(@Nullable OpenAiErrorDto error) {}
