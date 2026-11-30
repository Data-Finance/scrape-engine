package it.datafinance.scrape_engine.adapter.out.openai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record OpenAiInputFileDto(
    String type, String filename, @JsonProperty("file_data") String fileData)
    implements OpenAiInputContentDto {}
