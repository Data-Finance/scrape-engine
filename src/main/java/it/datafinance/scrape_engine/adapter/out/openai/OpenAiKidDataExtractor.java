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
import it.datafinance.scrape_engine.domain.model.KidData;
import it.datafinance.scrape_engine.infrastructure.http.RestApiClient;
import it.datafinance.scrape_engine.infrastructure.http.RestApiException;
import it.datafinance.scrape_engine.infrastructure.pdf.PdfTrimmer;
import java.io.UncheckedIOException;
import java.net.URI;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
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
  private final KidValidityDateReader validityDateReader;
  private final URI responsesUri;

  OpenAiKidDataExtractor(
      RestApiClient restApiClient,
      PdfTrimmer pdfTrimmer,
      OpenAiProperties properties,
      OpenAiRequestMapper requestMapper,
      OpenAiResponseMapper responseMapper,
      RateLimiter rateLimiter,
      KidValidityDateReader validityDateReader) {
    this.validityDateReader = validityDateReader;
    this.restApiClient = restApiClient;
    this.pdfTrimmer = pdfTrimmer;
    this.properties = properties;
    this.requestMapper = requestMapper;
    this.responseMapper = responseMapper;
    this.rateLimiter = rateLimiter;
    String base = properties.baseUrl().toString();
    this.responsesUri =
        URI.create(
            (base.endsWith("/") ? base.substring(0, base.length() - 1) : base) + "/responses");
    if (properties.apiKey().isBlank()) {
      log.warn(
          "openai.api-key is not set (OPENAI_API_KEY): every KID extraction will be stored as FAILED");
    }
  }

  @Override
  public KidExtractionResult extract(String fileName, byte[] pdf) {
    String apiKey = properties.apiKey();
    if (apiKey.isBlank()) {
      throw new KidExtractionException("OpenAI API key is not configured: set OPENAI_API_KEY");
    }
    byte[] trimmed;
    try {
      trimmed = pdfTrimmer.keepFirstPages(pdf, properties.maxPages());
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
              requestMapper.toRequest(fileName, trimmed),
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
        "OpenAI response {} for {}: status {}, usage {}",
        response.id(),
        fileName,
        response.status(),
        response.usage());
    return withValidityDateFromPdf(fileName, trimmed, responseMapper.toResult(response));
  }

  /**
   * The validity date printed in the KID header is authoritative: when it can be read from the PDF
   * text it replaces the one returned by the model.
   */
  private KidExtractionResult withValidityDateFromPdf(
      String fileName, byte[] pdf, KidExtractionResult result) {
    if (!(result instanceof KidExtractionResult.Extracted extracted)) {
      return result;
    }
    Optional<LocalDate> fromPdf = validityDateReader.read(fileName, pdf);
    if (fromPdf.isEmpty()) {
      return result;
    }
    KidData data = extracted.data();
    LocalDate date = fromPdf.get();
    if (date.equals(data.validityDate())) {
      return result;
    }
    log.warn(
        "KID validity date of {}: model returned {}, the PDF says {}; using the PDF date",
        fileName,
        data.validityDate(),
        date);
    KidData corrected =
        new KidData(
            data.fundName(),
            date,
            data.isin(),
            data.summaryRiskIndicator(),
            data.recommendedHoldingPeriodYears(),
            data.entryCostPct(),
            data.exitCostBeforePeriodPct(),
            data.ongoingManagementCostsPct(),
            data.transactionCostsPct());
    return new KidExtractionResult.Extracted(
        corrected,
        extracted.rawJson(),
        extracted.model(),
        extracted.responseId(),
        extracted.usage());
  }
}
