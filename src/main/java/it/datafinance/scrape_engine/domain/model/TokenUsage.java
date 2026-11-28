package it.datafinance.scrape_engine.domain.model;

/** Tokens consumed by one extraction call. */
public record TokenUsage(int inputTokens, int outputTokens, int totalTokens) {}
