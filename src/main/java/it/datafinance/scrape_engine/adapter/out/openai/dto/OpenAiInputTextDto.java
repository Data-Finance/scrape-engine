package it.datafinance.scrape_engine.adapter.out.openai.dto;

public record OpenAiInputTextDto(String type, String text) implements OpenAiInputContentDto {}
