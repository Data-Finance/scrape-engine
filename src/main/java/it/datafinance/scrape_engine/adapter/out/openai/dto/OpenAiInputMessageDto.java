package it.datafinance.scrape_engine.adapter.out.openai.dto;

import java.util.List;

public record OpenAiInputMessageDto(String role, List<OpenAiInputContentDto> content) {}
