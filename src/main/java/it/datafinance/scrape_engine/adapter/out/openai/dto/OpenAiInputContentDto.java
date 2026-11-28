package it.datafinance.scrape_engine.adapter.out.openai.dto;

public sealed interface OpenAiInputContentDto permits OpenAiInputTextDto, OpenAiInputFileDto {}
