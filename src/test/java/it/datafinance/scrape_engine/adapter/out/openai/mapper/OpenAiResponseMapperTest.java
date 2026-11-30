package it.datafinance.scrape_engine.adapter.out.openai.mapper;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import it.datafinance.scrape_engine.adapter.out.openai.OpenAiTestSupport;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiResponseDto;
import it.datafinance.scrape_engine.application.exception.KidExtractionException;
import it.datafinance.scrape_engine.application.port.out.KidExtractionResult;
import it.datafinance.scrape_engine.domain.model.TokenUsage;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class OpenAiResponseMapperTest {

  private final JsonMapper jsonMapper = JsonMapper.builder().build();
  private final OpenAiResponseMapper mapper = new OpenAiResponseMapper(jsonMapper);

  private OpenAiResponseDto response(String json) {
    return jsonMapper.readValue(json, OpenAiResponseDto.class);
  }

  /** A completed response whose single message carries the given content parts JSON. */
  private static String completed(String contentJson) {
    return """
    {"id":"resp_1","status":"completed","model":"gpt-6-luna",
     "output":[{"type":"message","role":"assistant","phase":"final_answer","content":%s}],
     "usage":{"input_tokens":10,"output_tokens":2,"total_tokens":12}}
    """
        .formatted(contentJson);
  }

  private static String outputText(String kidJson) {
    return "[{\"type\":\"output_text\",\"text\":\"" + kidJson.replace("\"", "\\\"") + "\"}]";
  }

  private static final String VALID_KID =
      "{\"fund_name\":\"F\",\"validity_date\":null,\"isin\":null,\"summary_risk_indicator\":4,"
          + "\"recommended_holding_period_years\":3,\"entry_cost_pct\":1,"
          + "\"exit_cost_before_period_pct\":0,\"ongoing_management_costs_pct\":2.5,"
          + "\"transaction_costs_pct\":0.3}";

  @Test
  void should_returnExtracted_when_responseIsCompleted() {
    KidExtractionResult result = mapper.toResult(response(OpenAiTestSupport.SUCCESS_RESPONSE));

    assertSoftly(softly ->
        softly
            .assertThat(result)
            .isInstanceOfSatisfying(
                KidExtractionResult.Extracted.class,
                e -> {
                  softly.assertThat(e.data().fundName()).isEqualTo("Eurizon Investo Smart 10");
                  softly
                      .assertThat(e.data().validityDate())
                      .isEqualTo(LocalDate.parse("2026-02-14"));
                  softly.assertThat(e.data().isin()).isEqualTo("IT0005506610");
                  softly.assertThat(e.data().summaryRiskIndicator()).isEqualTo(3);
                  softly.assertThat(e.data().recommendedHoldingPeriodYears()).isEqualTo(5);
                  softly.assertThat(e.data().entryCostPct()).isEqualByComparingTo("0.0");
                  softly.assertThat(e.data().exitCostBeforePeriodPct()).isEqualByComparingTo("0.0");
                  softly
                      .assertThat(e.data().ongoingManagementCostsPct())
                      .isEqualByComparingTo("1.52");
                  softly.assertThat(e.data().transactionCostsPct()).isEqualByComparingTo("0.1");
                  softly.assertThat(e.rawJson()).startsWith("{\"fund_name\"");
                  softly.assertThat(e.model()).isEqualTo("gpt-6-luna");
                  softly.assertThat(e.responseId()).isEqualTo("resp_abc");
                  softly.assertThat(e.usage()).isEqualTo(new TokenUsage(5210, 120, 5330));
                }));
  }

  @Test
  void should_returnNullDateAndIsin_when_modelReturnsNull() {
    KidExtractionResult result = mapper.toResult(response(completed(outputText(VALID_KID))));

    assertSoftly(softly ->
        softly
            .assertThat(result)
            .isInstanceOfSatisfying(
                KidExtractionResult.Extracted.class,
                e -> {
                  softly.assertThat(e.data().validityDate()).isNull();
                  softly.assertThat(e.data().isin()).isNull();
                }));
  }

  @Test
  void should_returnRefused_when_modelRefuses() {
    KidExtractionResult result =
        mapper.toResult(
            response(
                completed(
                    "[{\"type\":\"refusal\",\"refusal\":\"I'm sorry, I can't help with that.\"}]")));

    assertSoftly(softly ->
        softly
            .assertThat(result)
            .isInstanceOfSatisfying(
                KidExtractionResult.Refused.class,
                r -> {
                  softly.assertThat(r.refusal()).isEqualTo("I'm sorry, I can't help with that.");
                  softly.assertThat(r.responseId()).isEqualTo("resp_1");
                  softly.assertThat(r.usage()).isEqualTo(new TokenUsage(10, 2, 12));
                }));
  }

  @Test
  void should_pickFinalAnswer_when_commentaryMessageFollows() {
    String json =
        """
        {"id":"resp_1","status":"completed","model":"m","output":[
          {"type":"reasoning"},
          {"type":"message","phase":"final_answer","content":%s},
          {"type":"message","phase":"commentary","content":[{"type":"output_text","text":"thinking"}]}
        ]}
        """
            .formatted(outputText(VALID_KID));

    KidExtractionResult result = mapper.toResult(response(json));

    assertSoftly(softly ->
        softly
            .assertThat(result)
            .isInstanceOfSatisfying(
                KidExtractionResult.Extracted.class,
                e -> softly.assertThat(e.data().fundName()).isEqualTo("F")));
  }

  @Test
  void should_pickFinalAnswer_when_commentaryMessageComesFirst() {
    String json =
        """
        {"id":"resp_1","status":"completed","model":"m","output":[
          {"type":"message","phase":"commentary","content":[{"type":"output_text","text":"thinking"}]},
          {"type":"message","phase":"final_answer","content":%s}
        ]}
        """
            .formatted(outputText(VALID_KID));

    KidExtractionResult result = mapper.toResult(response(json));

    assertSoftly(softly ->
        softly
            .assertThat(result)
            .isInstanceOfSatisfying(
                KidExtractionResult.Extracted.class,
                e -> softly.assertThat(e.data().fundName()).isEqualTo("F")));
  }

  @Test
  void should_pickLastMessage_when_noPhaseIsSet() {
    String json =
        """
        {"id":"resp_1","status":"completed","model":"m","output":[
          {"type":"message","content":[{"type":"output_text","text":"first"}]},
          {"type":"message","content":%s}
        ]}
        """
            .formatted(outputText(VALID_KID));

    KidExtractionResult result = mapper.toResult(response(json));

    assertSoftly(softly ->
        softly
            .assertThat(result)
            .isInstanceOfSatisfying(
                KidExtractionResult.Extracted.class,
                e -> softly.assertThat(e.data().fundName()).isEqualTo("F")));
  }

  @Test
  void should_throwWithMetadata_when_responseIsIncomplete() {
    OpenAiResponseDto incomplete =
        response(
            """
            {"id":"resp_9","status":"incomplete","model":"gpt-6-luna",
             "incomplete_details":{"reason":"max_output_tokens"},
             "usage":{"input_tokens":1,"output_tokens":512,"total_tokens":513}}
            """);

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> mapper.toResult(incomplete))
            .isInstanceOfSatisfying(
                KidExtractionException.class,
                e -> {
                  softly
                      .assertThat(e.getMessage())
                      .isEqualTo("OpenAI response incomplete: max_output_tokens");
                  softly.assertThat(e.responseId()).isEqualTo("resp_9");
                  softly.assertThat(e.model()).isEqualTo("gpt-6-luna");
                  softly.assertThat(e.usage()).isEqualTo(new TokenUsage(1, 512, 513));
                }));
  }

  @Test
  void should_throw_when_responseFailed() {
    OpenAiResponseDto failed =
        response("{\"id\":\"r\",\"status\":\"failed\",\"error\":{\"message\":\"server error\"}}");

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> mapper.toResult(failed))
            .isInstanceOf(KidExtractionException.class)
            .hasMessage("OpenAI response failed: server error"));
  }

  @Test
  void should_throw_when_textIsNotJson() {
    OpenAiResponseDto invalid =
        response(completed("[{\"type\":\"output_text\",\"text\":\"nope\"}]"));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> mapper.toResult(invalid))
            .isInstanceOfSatisfying(
                KidExtractionException.class,
                e -> {
                  softly.assertThat(e.getMessage()).startsWith("Invalid KID data from OpenAI");
                  softly.assertThat(e.getCause()).isNotNull();
                  softly.assertThat(e.responseId()).isEqualTo("resp_1");
                }));
  }

  @Test
  void should_readDayBeforeMonth_when_dateIsDayMonthYear() {
    OpenAiResponseDto response =
        response(
            completed(
                outputText(
                    VALID_KID.replace(
                        "\"validity_date\":null", "\"validity_date\":\"05/02/2026\""))));

    KidExtractionResult result = mapper.toResult(response);

    assertSoftly(softly ->
        softly
            .assertThat(result)
            .isInstanceOfSatisfying(
                KidExtractionResult.Extracted.class,
                e ->
                    softly
                        .assertThat(e.data().validityDate())
                        .isEqualTo(LocalDate.of(2026, 2, 5))));
  }

  @ParameterizedTest
  @ValueSource(strings = {"2026-02-14", "14/2/2026", "31/02/2026", "14-02-2026"})
  void should_throw_when_dateIsNotAValidDayMonthYear(String date) {
    OpenAiResponseDto invalid =
        response(
            completed(
                outputText(
                    VALID_KID.replace(
                        "\"validity_date\":null", "\"validity_date\":\"" + date + "\""))));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> mapper.toResult(invalid))
            .isInstanceOf(KidExtractionException.class)
            .hasMessageStartingWith("Invalid KID data from OpenAI"));
  }

  @Test
  void should_throw_when_dataViolatesDomainRules() {
    OpenAiResponseDto invalid =
        response(
            completed(
                outputText(
                    VALID_KID.replace(
                        "\"summary_risk_indicator\":4", "\"summary_risk_indicator\":9"))));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> mapper.toResult(invalid))
            .isInstanceOf(KidExtractionException.class)
            .hasMessageStartingWith("Invalid KID data from OpenAI"));
  }

  @Test
  void should_throw_when_responseHasNoMessage() {
    OpenAiResponseDto empty =
        response("{\"id\":\"r\",\"status\":\"completed\",\"output\":[{\"type\":\"reasoning\"}]}");

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> mapper.toResult(empty))
            .isInstanceOf(KidExtractionException.class)
            .hasMessage("OpenAI response has no message"));
  }

  @Test
  void should_describeOpenAiError_when_bodyIsOpenAiError() {
    String message =
        mapper.describeHttpError(
            401,
            "{\"error\":{\"message\":\"Incorrect API key provided\",\"type\":\"invalid_request_error\",\"code\":\"invalid_api_key\"}}");

    assertSoftly(softly ->
        softly
            .assertThat(message)
            .isEqualTo("OpenAI call failed: HTTP 401 invalid_api_key: Incorrect API key provided"));
  }

  @Test
  void should_fallBackToTruncatedBody_when_bodyIsNotOpenAiError() {
    String body = "x".repeat(800);

    String message = mapper.describeHttpError(502, body);

    assertSoftly(softly -> {
      softly.assertThat(message).isEqualTo("OpenAI call failed: HTTP 502: " + "x".repeat(500));
      softly
          .assertThat(mapper.describeHttpError(500, null))
          .isEqualTo("OpenAI call failed: HTTP 500");
    });
  }
}
