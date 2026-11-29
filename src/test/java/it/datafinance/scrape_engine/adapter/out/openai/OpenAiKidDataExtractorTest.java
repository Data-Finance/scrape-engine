package it.datafinance.scrape_engine.adapter.out.openai;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.times;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import it.datafinance.scrape_engine.adapter.out.openai.config.OpenAiProperties;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiInputFileDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiResponseDto;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiResponseRequestDto;
import it.datafinance.scrape_engine.adapter.out.openai.mapper.OpenAiRequestMapper;
import it.datafinance.scrape_engine.adapter.out.openai.mapper.OpenAiResponseMapper;
import it.datafinance.scrape_engine.application.exception.KidExtractionException;
import it.datafinance.scrape_engine.application.port.out.KidExtractionResult;
import it.datafinance.scrape_engine.infrastructure.http.RestApiClient;
import it.datafinance.scrape_engine.infrastructure.http.RestApiException;
import it.datafinance.scrape_engine.infrastructure.pdf.PdfTrimmer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class OpenAiKidDataExtractorTest {

  private static final byte[] PDF = "full pdf".getBytes();
  private static final byte[] TRIMMED = "trimmed".getBytes();
  private static final URI RESPONSES = URI.create("https://api.openai.com/v1/responses");

  private final JsonMapper jsonMapper = JsonMapper.builder().build();

  @Mock private RestApiClient restApiClient;
  @Mock private PdfTrimmer pdfTrimmer;

  private OpenAiKidDataExtractor extractor(OpenAiProperties properties) {
    return extractor(properties, rateLimiter(100));
  }

  private OpenAiKidDataExtractor extractor(OpenAiProperties properties, RateLimiter rateLimiter) {
    return new OpenAiKidDataExtractor(
        restApiClient,
        pdfTrimmer,
        properties,
        new OpenAiRequestMapper(properties, jsonMapper),
        new OpenAiResponseMapper(jsonMapper),
        rateLimiter,
        new KidValidityDateReader((pdf, maxPages) -> pdfText));
  }

  // Text the stub PDF reader returns for the trimmed PDF
  private String pdfText = "";

  @Test
  void should_useValidityDateFromPdf_when_modelReturnsADifferentDate() {
    pdfText = "Prodotto: Eurizon Investo Smart 10\nData validità KID: 27/02/2026\n";
    given(pdfTrimmer.keepFirstPages(PDF, 4)).willReturn(TRIMMED);
    given(restApiClient.post(eq(RESPONSES), any(), any(), eq(OpenAiResponseDto.class)))
        .willReturn(successResponse());

    KidExtractionResult result = extractor(OpenAiTestSupport.properties()).extract("kid.pdf", PDF);

    assertSoftly(softly ->
        softly
            .assertThat(result)
            .isInstanceOfSatisfying(
                KidExtractionResult.Extracted.class,
                e -> {
                  softly.assertThat(e.data().validityDate()).isEqualTo(LocalDate.of(2026, 2, 27));
                  softly.assertThat(e.data().fundName()).isEqualTo("Eurizon Investo Smart 10");
                  softly.assertThat(e.responseId()).isEqualTo("resp_abc");
                }));
  }

  @Test
  void should_keepModelValidityDate_when_pdfTextHasNoDate() {
    pdfText = "Prodotto: Eurizon Investo Smart 10\n";
    given(pdfTrimmer.keepFirstPages(PDF, 4)).willReturn(TRIMMED);
    given(restApiClient.post(eq(RESPONSES), any(), any(), eq(OpenAiResponseDto.class)))
        .willReturn(successResponse());

    KidExtractionResult result = extractor(OpenAiTestSupport.properties()).extract("kid.pdf", PDF);

    assertSoftly(softly ->
        softly
            .assertThat(result)
            .isInstanceOfSatisfying(
                KidExtractionResult.Extracted.class,
                e ->
                    softly
                        .assertThat(e.data().validityDate())
                        .isEqualTo(LocalDate.of(2026, 2, 14))));
  }

  private static RateLimiter rateLimiter(int callsPerHour) {
    return RateLimiter.of(
        "openai-test",
        RateLimiterConfig.custom()
            .limitForPeriod(callsPerHour)
            .limitRefreshPeriod(Duration.ofHours(1))
            .timeoutDuration(Duration.ZERO)
            .build());
  }

  @Test
  void should_throwWithoutCallingOpenAi_when_rateLimitIsExhausted() {
    given(pdfTrimmer.keepFirstPages(PDF, 4)).willReturn(TRIMMED);
    given(restApiClient.post(eq(RESPONSES), any(), any(), eq(OpenAiResponseDto.class)))
        .willReturn(successResponse());
    OpenAiKidDataExtractor extractor = extractor(OpenAiTestSupport.properties(), rateLimiter(1));
    extractor.extract("first.pdf", PDF);

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> extractor.extract("second.pdf", PDF))
            .isInstanceOf(KidExtractionException.class)
            .hasMessageContaining("rate limit")
            .hasCauseInstanceOf(RequestNotPermitted.class));
    then(restApiClient)
        .should(times(1))
        .post(eq(RESPONSES), any(), any(), eq(OpenAiResponseDto.class));
  }

  private OpenAiResponseDto successResponse() {
    return jsonMapper.readValue(OpenAiTestSupport.SUCCESS_RESPONSE, OpenAiResponseDto.class);
  }

  @Test
  void should_postTrimmedPdfWithBearerKey_when_callSucceeds() {
    given(pdfTrimmer.keepFirstPages(PDF, 4)).willReturn(TRIMMED);
    given(restApiClient.post(eq(RESPONSES), any(), any(), eq(OpenAiResponseDto.class)))
        .willReturn(successResponse());

    KidExtractionResult result = extractor(OpenAiTestSupport.properties()).extract("kid.pdf", PDF);

    ArgumentCaptor<Map<String, String>> headers = ArgumentCaptor.captor();
    ArgumentCaptor<Object> body = ArgumentCaptor.forClass(Object.class);
    then(restApiClient)
        .should()
        .post(eq(RESPONSES), headers.capture(), body.capture(), eq(OpenAiResponseDto.class));
    OpenAiResponseRequestDto request = (OpenAiResponseRequestDto) body.getValue();
    OpenAiInputFileDto file = (OpenAiInputFileDto) request.input().get(1).content().get(1);
    assertSoftly(softly -> {
      softly.assertThat(result).isInstanceOf(KidExtractionResult.Extracted.class);
      softly.assertThat(headers.getValue()).containsEntry("Authorization", "Bearer sk-test");
      softly.assertThat(file.filename()).isEqualTo("kid.pdf");
      softly
          .assertThat(file.fileData())
          .isEqualTo(
              "data:application/pdf;base64,"
                  + java.util.Base64.getEncoder().encodeToString(TRIMMED));
    });
  }

  @Test
  void should_notDoubleSlash_when_baseUrlHasTrailingSlash() {
    OpenAiProperties properties =
        OpenAiTestSupport.properties("sk-test", "https://api.openai.com/v1/", "none", null);
    given(pdfTrimmer.keepFirstPages(PDF, 4)).willReturn(TRIMMED);
    given(restApiClient.post(eq(RESPONSES), any(), any(), eq(OpenAiResponseDto.class)))
        .willReturn(successResponse());

    extractor(properties).extract("kid.pdf", PDF);

    then(restApiClient).should().post(eq(RESPONSES), any(), any(), eq(OpenAiResponseDto.class));
  }

  @Test
  void should_throwWithoutCallingAnything_when_apiKeyIsBlank() {
    OpenAiKidDataExtractor extractor =
        extractor(OpenAiTestSupport.properties("", "https://api.openai.com/v1", "none", null));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> extractor.extract("kid.pdf", PDF))
            .isInstanceOf(KidExtractionException.class)
            .hasMessageContaining("OPENAI_API_KEY"));
    then(restApiClient).shouldHaveNoInteractions();
    then(pdfTrimmer).shouldHaveNoInteractions();
  }

  @Test
  void should_throwOpenAiMessage_when_serverAnswersUnauthorized() {
    given(pdfTrimmer.keepFirstPages(PDF, 4)).willReturn(TRIMMED);
    given(restApiClient.post(any(), any(), any(), eq(OpenAiResponseDto.class)))
        .willThrow(
            new RestApiException(
                "POST -> HTTP 401",
                401,
                "{\"error\":{\"message\":\"Incorrect API key provided\",\"code\":\"invalid_api_key\"}}"));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(
                () -> extractor(OpenAiTestSupport.properties()).extract("kid.pdf", PDF))
            .isInstanceOf(KidExtractionException.class)
            .hasMessage("OpenAI call failed: HTTP 401 invalid_api_key: Incorrect API key provided")
            .hasCauseInstanceOf(RestApiException.class));
  }

  @Test
  void should_throw_when_networkFails() {
    given(pdfTrimmer.keepFirstPages(PDF, 4)).willReturn(TRIMMED);
    given(restApiClient.post(any(), any(), any(), eq(OpenAiResponseDto.class)))
        .willThrow(new RestApiException("POST failed: timeout", new IOException("timeout")));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(
                () -> extractor(OpenAiTestSupport.properties()).extract("kid.pdf", PDF))
            .isInstanceOf(KidExtractionException.class)
            .hasMessage("OpenAI call failed: POST failed: timeout"));
  }

  @Test
  void should_throwWithoutHttpCall_when_pdfIsUnreadable() {
    given(pdfTrimmer.keepFirstPages(any(), anyInt()))
        .willThrow(new UncheckedIOException(new IOException("bad pdf")));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(
                () -> extractor(OpenAiTestSupport.properties()).extract("kid.pdf", PDF))
            .isInstanceOf(KidExtractionException.class)
            .hasMessage("Cannot read the KID PDF kid.pdf"));
    then(restApiClient).shouldHaveNoInteractions();
  }
}
