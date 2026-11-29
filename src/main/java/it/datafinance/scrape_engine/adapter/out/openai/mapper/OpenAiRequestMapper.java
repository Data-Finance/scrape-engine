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
      """
      You are a precise data extraction engine for PRIIPs Key Information Documents (KID) \
      written in Italian. You return only the fields defined by the JSON schema.

      Rules:
      - The file may contain several KIDs one after the other (e.g. lump-sum investment and \
      savings plan, each numbered '1 / 3', '2 / 3', ...). Extract the data of the first KID only.
      - Extract values exactly as stated in the document. Never guess, estimate or compute a \
      value that is not written in the document.
      - Use only the visible content of the document pages. Ignore the PDF metadata (title, \
      author, subject, keywords, creator, producer, creation and modification dates) and the \
      file name: they are not part of the KID and must never be used as a source for any field, \
      in particular for the validity date.
      - Numbers use the Italian format: the comma is the decimal separator and the dot is the \
      thousands separator. Return percentages as plain numbers without the % sign \
      ('3,5%' -> 3.5, '0,10%' -> 0.1, '1.234,5' -> 1234.5). Do not convert percentages to \
      fractions.
      - Costs come from the 'Composizione dei costi' table. Take the percentage, never the euro \
      amount shown for the example investment, and ignore the 'Andamento dei costi nel tempo' / \
      'Incidenza annuale dei costi' totals.
      - If a cost is explicitly absent (e.g. 'Non addebitiamo una commissione di ingresso'), \
      return 0.0.
      - The validity date is in the header of the first page, in the section that starts with \
      'Prodotto: <product name>', on the line 'Data validità KID: dd/MM/yyyy'. Copy that date \
      exactly as printed (day first, zero-padded), without swapping day and month. Never use any \
      other date of the document (performance scenarios, past performance, legal references, \
      footers). Return null if that line is missing.
      - Return null for the ISIN only if no ISIN code appears in the document.\
      """;
  static final String USER_PROMPT =
      "Extract the structured data from the attached Italian KID document.";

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
