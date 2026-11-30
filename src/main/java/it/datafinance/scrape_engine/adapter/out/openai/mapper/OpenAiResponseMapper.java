package it.datafinance.scrape_engine.adapter.out.openai.mapper;

import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiErrorDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiErrorResponseDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiIncompleteDetailsDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiKidDataDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiOutputContentDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiOutputItemDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiResponseDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiUsageDto;
import it.datafinance.scrape_engine.application.exception.KidExtractionException;
import it.datafinance.scrape_engine.application.port.out.KidExtractionResult;
import it.datafinance.scrape_engine.domain.model.KidData;
import it.datafinance.scrape_engine.domain.model.TokenUsage;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
public class OpenAiResponseMapper {

  private static final Logger log = LoggerFactory.getLogger(OpenAiResponseMapper.class);

  /** The KID validity date as written in the document; strict, so 31/02/2026 is rejected. */
  static final DateTimeFormatter VALIDITY_DATE_FORMAT =
      DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

  private static final int MAX_BODY_LENGTH = 500;
  private static final String CALL_FAILED = "OpenAI call failed";

  private final JsonMapper jsonMapper;

  public OpenAiResponseMapper(JsonMapper jsonMapper) {
    this.jsonMapper = jsonMapper;
  }

  /**
   * @throws KidExtractionException when the response holds no usable data
   */
  public KidExtractionResult toResult(OpenAiResponseDto response) {
    String id = response.id();
    @Nullable String model = response.model();
    TokenUsage usage = toUsage(response.usage());

    if ("incomplete".equals(response.status())) {
      OpenAiIncompleteDetailsDto details = response.incompleteDetails();
      String reason = details == null ? null : details.reason();
      throw new KidExtractionException("OpenAI response incomplete: " + reason, id, model, usage);
    }
    if (!"completed".equals(response.status())) {
      OpenAiErrorDto error = response.error();
      String detail = error == null ? null : error.message();
      throw new KidExtractionException(
          "OpenAI response " + response.status() + ": " + detail, id, model, usage);
    }

    OpenAiOutputItemDto message =
        selectMessage(response.output())
            .orElseThrow(() ->
                new KidExtractionException("OpenAI response has no message", id, model, usage));
    List<OpenAiOutputContentDto> parts = message.content() == null ? List.of() : message.content();

    Optional<OpenAiOutputContentDto> refusal =
        parts.stream().filter(part -> "refusal".equals(part.type())).findFirst();
    if (refusal.isPresent()) {
      String text = refusal.get().refusal();
      return new KidExtractionResult.Refused(text == null ? "" : text, model, id, usage);
    }

    String text =
        parts.stream()
            .filter(part -> "output_text".equals(part.type()) && part.text() != null)
            .map(OpenAiOutputContentDto::text)
            .findFirst()
            .orElseThrow(() ->
                new KidExtractionException("OpenAI response has no output text", id, model, usage));
    return new KidExtractionResult.Extracted(parse(text, id, model, usage), text, model, id, usage);
  }

  /** Describes a failed HTTP call, using the OpenAI error body when it can be parsed. */
  public String describeHttpError(@Nullable Integer status, @Nullable String body) {
    String prefix = status == null ? CALL_FAILED : CALL_FAILED + ": HTTP " + status;
    if (body == null || body.isBlank()) {
      return prefix;
    }
    OpenAiErrorDto error = parseError(body);
    if (error != null && error.message() != null) {
      String code = error.code();
      return prefix + (code == null ? "" : " " + code) + ": " + error.message();
    }
    return prefix + ": " + truncate(body);
  }

  private @Nullable OpenAiErrorDto parseError(String body) {
    try {
      OpenAiErrorResponseDto parsed = jsonMapper.readValue(body, OpenAiErrorResponseDto.class);
      return parsed == null ? null : parsed.error();
    } catch (JacksonException e) {
      return null;
    }
  }

  private KidData parse(
      String text, String id, @Nullable String model, @Nullable TokenUsage usage) {
    try {
      OpenAiKidDataDto dto = jsonMapper.readValue(text, OpenAiKidDataDto.class);
      return toKidData(dto);
    } catch (JacksonException | DateTimeParseException | IllegalArgumentException e) {
      log.warn("Invalid KID data from OpenAI (response {}): {}", id, text, e);
      throw new KidExtractionException(
          "Invalid KID data from OpenAI: " + e.getMessage(), e, id, model, usage);
    }
  }

  private KidData toKidData(OpenAiKidDataDto dto) {
    String date = dto.validityDate();
    return new KidData(
        dto.fundName(),
        date == null || date.isBlank() ? null : LocalDate.parse(date, VALIDITY_DATE_FORMAT),
        dto.isin(),
        dto.summaryRiskIndicator(),
        dto.recommendedHoldingPeriodYears(),
        dto.entryCostPct(),
        dto.exitCostBeforePeriodPct(),
        dto.ongoingManagementCostsPct(),
        dto.transactionCostsPct());
  }

  /** The final answer, or the last message when none is flagged as such. */
  private Optional<OpenAiOutputItemDto> selectMessage(@Nullable List<OpenAiOutputItemDto> output) {
    if (output == null) {
      return Optional.empty();
    }
    List<OpenAiOutputItemDto> messages =
        output.stream().filter(item -> "message".equals(item.type())).toList();
    return messages.stream()
        .filter(item -> "final_answer".equals(item.phase()))
        .findFirst()
        .or(() -> messages.isEmpty() ? Optional.empty() : Optional.of(messages.getLast()));
  }

  private @Nullable TokenUsage toUsage(@Nullable OpenAiUsageDto usage) {
    return usage == null
        ? null
        : new TokenUsage(usage.inputTokens(), usage.outputTokens(), usage.totalTokens());
  }

  private static String truncate(String body) {
    return body.length() <= MAX_BODY_LENGTH ? body : body.substring(0, MAX_BODY_LENGTH);
  }
}
