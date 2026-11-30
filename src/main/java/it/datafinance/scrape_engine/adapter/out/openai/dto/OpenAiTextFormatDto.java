package it.datafinance.scrape_engine.adapter.out.openai.dto;

import tools.jackson.databind.JsonNode;

public record OpenAiTextFormatDto(String type, String name, boolean strict, JsonNode schema) {}
