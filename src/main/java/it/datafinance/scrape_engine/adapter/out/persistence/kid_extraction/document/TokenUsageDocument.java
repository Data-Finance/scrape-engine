package it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction.document;

public record TokenUsageDocument(int inputTokens, int outputTokens, int totalTokens) {}
