package it.datafinance.scrape_engine.adapter.out.openai.mapper;

import it.datafinance.scrape_engine.adapter.out.openai.config.OpenAiProperties;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiInputFileDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiInputMessageDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiInputTextDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiReasoningDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiResponseRequestDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiTextDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiTextFormatDto;
import java.io.IOException;
import java.io.InputStream;
import java.util.Base64;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class OpenAiRequestMapper {

  static final String SCHEMA_RESOURCE = "openai/kid-data-schema.json";
  static final String SCHEMA_NAME = "kid_data";
  static final String SYSTEM_PROMPT =
      "You are a precise data extraction engine for financial Key Information Documents (KID) "
          + "written in Italian. Extract exact percentages (convert '3,5%' to 3.5), dates in "
          + "YYYY-MM-DD, and constraints from the cost and risk tables.";
  static final String USER_PROMPT = "Extract the structured data from this Italian KID document:";

  private final OpenAiProperties properties;
  private final JsonNode schema;

  public OpenAiRequestMapper(OpenAiProperties properties, JsonMapper jsonMapper) {
    this.properties = properties;
    this.schema = loadSchema(jsonMapper);
  }

  public OpenAiResponseRequestDto toRequest(String fileName, byte[] pdf) {
    String fileData = "data:application/pdf;base64," + Base64.getEncoder().encodeToString(pdf);
    List<OpenAiInputMessageDto> input =
        List.of(
            new OpenAiInputMessageDto(
                "system", List.of(new OpenAiInputTextDto("input_text", SYSTEM_PROMPT))),
            new OpenAiInputMessageDto(
                "user",
                List.of(
                    new OpenAiInputTextDto("input_text", USER_PROMPT),
                    new OpenAiInputFileDto("input_file", fileName, fileData))));
    return new OpenAiResponseRequestDto(
        properties.model(),
        input,
        new OpenAiTextDto(new OpenAiTextFormatDto("json_schema", SCHEMA_NAME, true, schema)),
        reasoning(),
        properties.temperature(),
        properties.maxOutputTokens(),
        false);
  }

  private @Nullable OpenAiReasoningDto reasoning() {
    String effort = properties.reasoningEffort();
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
