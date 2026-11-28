package it.datafinance.scrape_engine.adapter.out.openai.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.List;
import org.jspecify.annotations.Nullable;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record OpenAiResponseRequestDto(
    String model,
    List<OpenAiInputMessageDto> input,
    OpenAiTextDto text,
    @Nullable OpenAiReasoningDto reasoning,
    @Nullable BigDecimal temperature,
    @JsonProperty("max_output_tokens") int maxOutputTokens,
    boolean store) {}
