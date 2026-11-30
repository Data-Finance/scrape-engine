package it.datafinance.scrape_engine.adapter.out.openai;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import it.datafinance.scrape_engine.adapter.out.openai.config.OpenAiProperties;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiResponseDto;
import it.datafinance.scrape_engine.adapter.out.openai.mapper.OpenAiRequestMapper;
import it.datafinance.scrape_engine.adapter.out.openai.mapper.OpenAiResponseMapper;
import it.datafinance.scrape_engine.application.exception.KidExtractionException;
import it.datafinance.scrape_engine.application.port.out.KidDataExtractor;
import it.datafinance.scrape_engine.application.port.out.KidExtractionResult;
import it.datafinance.scrape_engine.domain.model.ExtractionPrompt;
import it.datafinance.scrape_engine.infrastructure.http.RestApiClient;
import it.datafinance.scrape_engine.infrastructure.http.RestApiException;
import it.datafinance.scrape_engine.infrastructure.pdf.PdfTrimmer;
import java.io.UncheckedIOException;
import java.net.URI;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

/**
 * Extracts the KID data by sending the first pages of the PDF to the OpenAI Responses API. Calls go
 * through the {@code openai} rate limiter, which blocks until a permit is available.
 */
@Component
class OpenAiKidDataExtractor implements KidDataExtractor {

  private static final Logger log = LoggerFactory.getLogger(OpenAiKidDataExtractor.class);

  private final RestApiClient restApiClient;
  private final PdfTrimmer pdfTrimmer;
  private final OpenAiProperties properties;
  private final OpenAiRequestMapper requestMapper;
  private final OpenAiResponseMapper responseMapper;
  private final RateLimiter rateLimiter;
  private final URI responsesUri;

  OpenAiKidDataExtractor(
      RestApiClient restApiClient,
      PdfTrimmer pdfTrimmer,
      OpenAiProperties properties,
      OpenAiRequestMapper requestMapper,
      OpenAiResponseMapper responseMapper,
      RateLimiter rateLimiter) {
    this.restApiClient = restApiClient;
    this.pdfTrimmer = pdfTrimmer;
    this.properties = properties;
    this.requestMapper = requestMapper;
    this.responseMapper = responseMapper;
    this.rateLimiter = rateLimiter;
    this.responsesUri = properties.responsesUri();
    if (properties.apiKey().isBlank()) {
      log.warn(
          "openai.api-key is not set (OPENAI_API_KEY): every KID extraction will be stored as FAILED");
    }
  }

  @Override
  public KidExtractionResult extract(ExtractionPrompt prompt, String fileName, byte[] pdf) {
    String apiKey = properties.apiKey();
    if (apiKey.isBlank()) {
      throw new KidExtractionException("OpenAI API key is not configured: set OPENAI_API_KEY");
    }
    byte[] trimmed;
    try {
      trimmed = pdfTrimmer.keepFirstPages(pdf, prompt.maxPages());
    } catch (UncheckedIOException | IllegalArgumentException e) {
      throw new KidExtractionException("Cannot read the KID PDF " + fileName, e);
    }
    try {
      RateLimiter.waitForPermission(rateLimiter);
    } catch (RequestNotPermitted e) {
      throw new KidExtractionException(
          "OpenAI rate limit: no permit within the timeout for " + fileName, e);
    }
    OpenAiResponseDto response;
    try {
      response =
          restApiClient.post(
              responsesUri,
              Map.of(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey),
              requestMapper.toRequest(prompt, fileName, trimmed),
              OpenAiResponseDto.class);
    } catch (RestApiException e) {
      Integer status = e.statusCode();
      String message =
          status == null
              ? "OpenAI call failed: " + e.getMessage()
              : responseMapper.describeHttpError(status, e.responseBody());
      throw new KidExtractionException(message, e);
    }
    log.debug(
        "OpenAI response {} for {} (prompt {} v{}): status {}, usage {}",
        response.id(),
        fileName,
        prompt.issuer(),
        prompt.version(),
        response.status(),
        response.usage());
    return responseMapper.toResult(response);
  }
}
