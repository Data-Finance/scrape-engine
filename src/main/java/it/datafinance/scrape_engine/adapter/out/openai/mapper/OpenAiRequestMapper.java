package it.datafinance.scrape_engine.adapter.out.openai.mapper;

import it.datafinance.scrape_engine.adapter.out.openai.config.OpenAiProperties;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiInputFileDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiInputMessageDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiInputTextDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiReasoningDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiResponseRequestDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiTextDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiTextFormatDto;
import it.datafinance.scrape_engine.domain.model.ExtractionPrompt;
import java.io.IOException;
import java.io.InputStream;
import java.util.Base64;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Builds the Responses API request from the prompt: a null reasoning effort or temperature is
 * omitted, a null maximum of output tokens falls back to {@code openai.max-output-tokens}.
 */
@Component
public class OpenAiRequestMapper {

  static final String SCHEMA_RESOURCE = "openai/kid-data-schema.json";
  static final String SCHEMA_NAME = "kid_data";

  private final OpenAiProperties properties;
  private final JsonNode schema;

  public OpenAiRequestMapper(OpenAiProperties properties, JsonMapper jsonMapper) {
    this.properties = properties;
    this.schema = loadSchema(jsonMapper);
  }

  public OpenAiResponseRequestDto toRequest(ExtractionPrompt prompt, String fileName, byte[] pdf) {
    String fileData = "data:application/pdf;base64," + Base64.getEncoder().encodeToString(pdf);
    List<OpenAiInputMessageDto> input =
        List.of(
            new OpenAiInputMessageDto(
                "system", List.of(new OpenAiInputTextDto("input_text", prompt.systemPrompt()))),
            new OpenAiInputMessageDto(
                "user",
                List.of(
                    new OpenAiInputTextDto("input_text", prompt.userPrompt()),
                    new OpenAiInputFileDto("input_file", fileName, fileData))));
    return new OpenAiResponseRequestDto(
        prompt.model(),
        input,
        new OpenAiTextDto(new OpenAiTextFormatDto("json_schema", SCHEMA_NAME, true, schema)),
        reasoning(prompt),
        prompt.temperature(),
        prompt.maxOutputTokens() != null ? prompt.maxOutputTokens() : properties.maxOutputTokens(),
        false);
  }

  private @Nullable OpenAiReasoningDto reasoning(ExtractionPrompt prompt) {
    String effort = prompt.reasoningEffort();
    return effort == null || effort.isBlank() ? null : new OpenAiReasoningDto(effort.trim());
  }

  private static JsonNode loadSchema(JsonMapper jsonMapper) {
    try (InputStream in = new ClassPathResource(SCHEMA_RESOURCE).getInputStream()) {
      return jsonMapper.readTree(in);
    } catch (IOException | RuntimeException e) {
      throw new IllegalStateException("Cannot load the KID schema " + SCHEMA_RESOURCE, e);
    }
  }
}
