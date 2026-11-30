package it.datafinance.scrape_engine.application.service;

import it.datafinance.scrape_engine.application.ApplicationService;
import it.datafinance.scrape_engine.application.exception.KidExtractionException;
import it.datafinance.scrape_engine.application.port.in.ExtractKidDataUseCase;
import it.datafinance.scrape_engine.application.port.out.ExtractionPromptProvider;
import it.datafinance.scrape_engine.application.port.out.KidDataExtractor;
import it.datafinance.scrape_engine.application.port.out.KidExtractionRepository;
import it.datafinance.scrape_engine.application.port.out.KidExtractionResult;
import it.datafinance.scrape_engine.domain.model.ExtractionPrompt;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.KidExtraction;
import it.datafinance.scrape_engine.domain.model.KidExtractionStatus;
import it.datafinance.scrape_engine.domain.model.TokenUsage;
import java.time.Clock;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ApplicationService
class KidExtractionService implements ExtractKidDataUseCase {

  private static final Logger log = LoggerFactory.getLogger(KidExtractionService.class);

  private final ExtractionPromptProvider promptProvider;
  private final KidDataExtractor extractor;
  private final KidExtractionRepository repository;
  private final Clock clock;

  KidExtractionService(
      ExtractionPromptProvider promptProvider,
      KidDataExtractor extractor,
      KidExtractionRepository repository,
      Clock clock) {
    this.promptProvider = promptProvider;
    this.extractor = extractor;
    this.repository = repository;
    this.clock = clock;
  }

  @Override
  public KidExtraction extract(
      Issuer issuer, String productName, String isin, String fileName, byte[] pdf) {
    @Nullable ExtractionPrompt prompt = null;
    KidExtraction extraction;
    try {
      prompt = promptProvider.activePrompt(issuer);
      KidExtractionResult result = extractor.extract(prompt, fileName, pdf);
      extraction =
          switch (result) {
            case KidExtractionResult.Extracted extracted ->
                success(issuer, prompt.version(), productName, isin, fileName, extracted);
            case KidExtractionResult.Refused refused ->
                refused(issuer, prompt.version(), productName, isin, fileName, refused);
          };
    } catch (KidExtractionException e) {
      log.warn(
          "KID data extraction from {} ({}, ISIN {}) failed: {}",
          fileName,
          issuer,
          isin,
          e.getMessage());
      extraction =
          failed(
              issuer,
              promptVersion(prompt),
              productName,
              isin,
              fileName,
              e.getMessage(),
              e.model(),
              e.responseId(),
              e.usage());
    } catch (RuntimeException e) {
      log.warn(
          "KID data extraction from {} ({}, ISIN {}) failed unexpectedly",
          fileName,
          issuer,
          isin,
          e);
      extraction =
          failed(
              issuer,
              promptVersion(prompt),
              productName,
              isin,
              fileName,
              e.toString(),
              null,
              null,
              null);
    }
    return repository.save(extraction);
  }

  private static @Nullable Integer promptVersion(@Nullable ExtractionPrompt prompt) {
    return prompt == null ? null : prompt.version();
  }

  private KidExtraction success(
      Issuer issuer,
      int promptVersion,
      String productName,
      String isin,
      String fileName,
      KidExtractionResult.Extracted extracted) {
    log.info(
        "KID data extracted from {} ({}, ISIN {}, prompt v{}, model {}, response {}): {}",
        fileName,
        issuer,
        isin,
        promptVersion,
        extracted.model(),
        extracted.responseId(),
        extracted.rawJson());
    String extractedIsin = extracted.data().isin();
    if (extractedIsin != null && !extractedIsin.equals(isin)) {
      log.warn(
          "ISIN mismatch in {}: scraped {} but the document says {}",
          fileName,
          isin,
          extractedIsin);
    }
    return new KidExtraction(
        null,
        issuer,
        fileName,
        productName,
        isin,
        KidExtractionStatus.SUCCESS,
        extracted.data(),
        null,
        null,
        promptVersion,
        extracted.model(),
        extracted.responseId(),
        extracted.usage(),
        clock.instant());
  }

  private KidExtraction refused(
      Issuer issuer,
      int promptVersion,
      String productName,
      String isin,
      String fileName,
      KidExtractionResult.Refused refused) {
    log.warn(
        "KID data extraction from {} ({}, ISIN {}) refused by the model: {}",
        fileName,
        issuer,
        isin,
        refused.refusal());
    return new KidExtraction(
        null,
        issuer,
        fileName,
        productName,
        isin,
        KidExtractionStatus.REFUSED,
        null,
        refused.refusal(),
        null,
        promptVersion,
        refused.model(),
        refused.responseId(),
        refused.usage(),
        clock.instant());
  }

  private KidExtraction failed(
      Issuer issuer,
      @Nullable Integer promptVersion,
      String productName,
      String isin,
      String fileName,
      @Nullable String errorMessage,
      @Nullable String model,
      @Nullable String responseId,
      @Nullable TokenUsage usage) {
    return new KidExtraction(
        null,
        issuer,
        fileName,
        productName,
        isin,
        KidExtractionStatus.FAILED,
        null,
        null,
        errorMessage == null ? "unknown error" : errorMessage,
        promptVersion,
        model,
        responseId,
        usage,
        clock.instant());
  }
}
