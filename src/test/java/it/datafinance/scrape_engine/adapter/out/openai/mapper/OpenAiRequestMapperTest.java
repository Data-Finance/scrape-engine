package it.datafinance.scrape_engine.adapter.out.openai.mapper;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.fasterxml.jackson.annotation.JsonProperty;
import it.datafinance.scrape_engine.adapter.out.openai.OpenAiTestSupport;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiKidDataDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiResponseRequestDto;
import it.datafinance.scrape_engine.domain.model.ExtractionPrompt;
import it.datafinance.scrape_engine.domain.model.Issuer;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class OpenAiRequestMapperTest {

  private static final byte[] PDF = "%PDF-1.5 content".getBytes();

  private final JsonMapper jsonMapper = JsonMapper.builder().build();

  private JsonNode serialize(OpenAiRequestMapper mapper) {
    return serialize(mapper, OpenAiTestSupport.prompt("none", BigDecimal.ZERO, 512));
  }

  private JsonNode serialize(OpenAiRequestMapper mapper, ExtractionPrompt prompt) {
    OpenAiResponseRequestDto request = mapper.toRequest(prompt, "kid.pdf", PDF);
    return jsonMapper.readTree(jsonMapper.writeValueAsString(request));
  }

  @Test
  void should_buildRequestWithPdfAndSchema_when_fullyConfigured() {
    OpenAiRequestMapper mapper =
        new OpenAiRequestMapper(OpenAiTestSupport.properties(), jsonMapper);

    JsonNode json = serialize(mapper);

    JsonNode system = json.at("/input/0");
    JsonNode userText = json.at("/input/1/content/0");
    JsonNode userFile = json.at("/input/1/content/1");
    String fileData = userFile.get("file_data").asText();
    Set<String> topLevelKeys =
        StreamSupport.stream(json.propertyNames().spliterator(), false).collect(Collectors.toSet());
    assertSoftly(softly -> {
      softly
          .assertThat(topLevelKeys)
          .containsExactlyInAnyOrder(
              "model", "input", "text", "reasoning", "temperature", "max_output_tokens", "store");
      softly.assertThat(json.get("model").asText()).isEqualTo("gpt-test");
      softly.assertThat(json.get("store").asBoolean()).isFalse();
      softly.assertThat(json.get("max_output_tokens").asInt()).isEqualTo(512);
      softly.assertThat(json.at("/reasoning/effort").asText()).isEqualTo("none");
      softly.assertThat(json.get("temperature").decimalValue()).isEqualByComparingTo("0");
      softly.assertThat(system.get("role").asText()).isEqualTo("system");
      softly.assertThat(system.at("/content/0/type").asText()).isEqualTo("input_text");
      softly.assertThat(system.at("/content/0/text").asText()).isEqualTo("system text");
      softly.assertThat(json.at("/input/1/role").asText()).isEqualTo("user");
      softly.assertThat(userText.get("type").asText()).isEqualTo("input_text");
      softly.assertThat(userText.get("text").asText()).isEqualTo("user text");
      softly.assertThat(userFile.get("type").asText()).isEqualTo("input_file");
      softly.assertThat(userFile.get("filename").asText()).isEqualTo("kid.pdf");
      softly.assertThat(fileData).startsWith("data:application/pdf;base64,");
      softly
          .assertThat(Base64.getDecoder().decode(fileData.substring(fileData.indexOf(',') + 1)))
          .isEqualTo(PDF);
      softly.assertThat(json.at("/text/format/type").asText()).isEqualTo("json_schema");
      softly.assertThat(json.at("/text/format/name").asText()).isEqualTo("kid_data");
      softly.assertThat(json.at("/text/format/strict").asBoolean()).isTrue();
      softly.assertThat(json.at("/text/format/schema/type").asText()).isEqualTo("object");
    });
  }

  @Test
  void should_useAllPromptSettings_when_promptSetsThem() {
    OpenAiRequestMapper mapper =
        new OpenAiRequestMapper(OpenAiTestSupport.properties(), jsonMapper);
    ExtractionPrompt prompt =
        new ExtractionPrompt(
            Issuer.UNICREDIT, 2, "gpt-other", "low", new BigDecimal("0.7"), 900, "s", "u", 3);

    JsonNode json = serialize(mapper, prompt);

    assertSoftly(softly -> {
      softly.assertThat(json.get("model").asText()).isEqualTo("gpt-other");
      softly.assertThat(json.at("/reasoning/effort").asText()).isEqualTo("low");
      softly.assertThat(json.get("temperature").decimalValue()).isEqualByComparingTo("0.7");
      softly.assertThat(json.get("max_output_tokens").asInt()).isEqualTo(900);
    });
  }

  @Test
  void should_sendReasoningWithoutTemperature_when_promptTemperatureIsNull() {
    OpenAiRequestMapper mapper =
        new OpenAiRequestMapper(OpenAiTestSupport.properties(), jsonMapper);

    JsonNode json = serialize(mapper, OpenAiTestSupport.prompt("medium", null, 512));

    assertSoftly(softly -> {
      softly.assertThat(json.at("/reasoning/effort").asText()).isEqualTo("medium");
      softly.assertThat(json.has("temperature")).isFalse();
    });
  }

  @Test
  void should_omitReasoningAndTemperature_when_promptLeavesThemNull() {
    OpenAiRequestMapper mapper =
        new OpenAiRequestMapper(OpenAiTestSupport.properties(), jsonMapper);

    JsonNode json = serialize(mapper, OpenAiTestSupport.prompt(null, null, 512));

    assertSoftly(softly -> {
      softly.assertThat(json.has("reasoning")).isFalse();
      softly.assertThat(json.has("temperature")).isFalse();
    });
  }

  @Test
  void should_useConfiguredMaxOutputTokens_when_promptHasNone() {
    OpenAiRequestMapper mapper =
        new OpenAiRequestMapper(OpenAiTestSupport.properties(), jsonMapper);

    JsonNode json = serialize(mapper, OpenAiTestSupport.prompt("none", BigDecimal.ZERO, null));

    assertSoftly(softly -> softly.assertThat(json.get("max_output_tokens").asInt()).isEqualTo(512));
  }

  @Test
  void should_keepBigDecimalTemperature_when_serializing() {
    OpenAiRequestMapper mapper =
        new OpenAiRequestMapper(OpenAiTestSupport.properties(), jsonMapper);

    JsonNode json = serialize(mapper, OpenAiTestSupport.prompt("none", new BigDecimal("0.2"), 512));

    assertSoftly(softly ->
        softly.assertThat(json.get("temperature").decimalValue()).isEqualByComparingTo("0.2"));
  }

  @Test
  void should_keepSchemaInSyncWithDto_when_schemaIsLoaded() {
    JsonNode schema =
        serialize(new OpenAiRequestMapper(OpenAiTestSupport.properties(), jsonMapper))
            .at("/text/format/schema");
    Set<String> dtoProperties =
        Arrays.stream(OpenAiKidDataDto.class.getDeclaredFields())
            .filter(field -> !field.isSynthetic())
            .map(field ->
                field.getAnnotation(JsonProperty.class) == null
                    ? field.getName()
                    : field.getAnnotation(JsonProperty.class).value())
            .collect(Collectors.toSet());
    Set<String> schemaProperties =
        StreamSupport.stream(schema.get("properties").propertyNames().spliterator(), false)
            .collect(Collectors.toSet());
    List<String> required =
        StreamSupport.stream(schema.get("required").spliterator(), false)
            .map(JsonNode::asText)
            .toList();

    assertSoftly(softly -> {
      softly.assertThat(schemaProperties).isEqualTo(dtoProperties);
      softly.assertThat(required).containsExactlyInAnyOrderElementsOf(dtoProperties);
      softly.assertThat(schema.get("additionalProperties").asBoolean(true)).isFalse();
    });
  }
}
