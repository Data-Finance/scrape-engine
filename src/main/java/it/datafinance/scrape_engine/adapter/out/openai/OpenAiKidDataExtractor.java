package it.datafinance.scrape_engine.adapter.out.openai;

import it.datafinance.scrape_engine.adapter.out.openai.config.OpenAiProperties;
import it.datafinance.scrape_engine.adapter.out.openai.dto.OpenAiResponseDto;
import it.datafinance.scrape_engine.adapter.out.openai.mapper.OpenAiRequestMapper;
import it.datafinance.scrape_engine.adapter.out.openai.mapper.OpenAiResponseMapper;
import it.datafinance.scrape_engine.application.exception.KidExtractionException;
import it.datafinance.scrape_engine.application.port.out.KidDataExtractor;
import it.datafinance.scrape_engine.application.port.out.KidExtractionResult;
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

/** Extracts the KID data by sending the first pages of the PDF to the OpenAI Responses API. */
@Component
class OpenAiKidDataExtractor implements KidDataExtractor {

  private static final Logger log = LoggerFactory.getLogger(OpenAiKidDataExtractor.class);

  private final RestApiClient restApiClient;
  private final PdfTrimmer pdfTrimmer;
  private final OpenAiProperties properties;
  private final OpenAiRequestMapper requestMapper;
  private final OpenAiResponseMapper responseMapper;
  private final URI responsesUri;

  OpenAiKidDataExtractor(
      RestApiClient restApiClient,
      PdfTrimmer pdfTrimmer,
      OpenAiProperties properties,
      OpenAiRequestMapper requestMapper,
      OpenAiResponseMapper responseMapper) {
    this.restApiClient = restApiClient;
    this.pdfTrimmer = pdfTrimmer;
    this.properties = properties;
    this.requestMapper = requestMapper;
    this.responseMapper = responseMapper;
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
    return responseMapper.toResult(response);
  }
}
