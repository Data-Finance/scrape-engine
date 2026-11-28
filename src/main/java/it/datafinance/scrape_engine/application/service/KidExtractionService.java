package it.datafinance.scrape_engine.application.service;

import it.datafinance.scrape_engine.application.ApplicationService;
import it.datafinance.scrape_engine.application.exception.KidExtractionException;
import it.datafinance.scrape_engine.application.port.in.ExtractKidDataUseCase;
import it.datafinance.scrape_engine.application.port.out.KidDataExtractor;
import it.datafinance.scrape_engine.application.port.out.KidExtractionRepository;
import it.datafinance.scrape_engine.application.port.out.KidExtractionResult;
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

  private final KidDataExtractor extractor;
  private final KidExtractionRepository repository;
  private final Clock clock;

  KidExtractionService(
      KidDataExtractor extractor, KidExtractionRepository repository, Clock clock) {
    this.extractor = extractor;
    this.repository = repository;
    this.clock = clock;
  }

  @Override
  public KidExtraction extract(String productName, String isin, String fileName, byte[] pdf) {
    KidExtraction extraction;
    try {
      KidExtractionResult result = extractor.extract(fileName, pdf);
      extraction =
          switch (result) {
            case KidExtractionResult.Extracted extracted ->
                success(productName, isin, fileName, extracted);
            case KidExtractionResult.Refused refused ->
                refused(productName, isin, fileName, refused);
          };
    } catch (KidExtractionException e) {
      log.warn("KID data extraction from {} (ISIN {}) failed: {}", fileName, isin, e.getMessage());
      extraction =
          failed(productName, isin, fileName, e.getMessage(), e.model(), e.responseId(), e.usage());
    } catch (RuntimeException e) {
      log.warn("KID data extraction from {} (ISIN {}) failed unexpectedly", fileName, isin, e);
      extraction = failed(productName, isin, fileName, e.toString(), null, null, null);
    }
    return repository.save(extraction);
  }

  private KidExtraction success(
      String productName, String isin, String fileName, KidExtractionResult.Extracted extracted) {
    log.info(
        "KID data extracted from {} (ISIN {}, model {}, response {}): {}",
        fileName,
        isin,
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
        fileName,
        productName,
        isin,
        KidExtractionStatus.SUCCESS,
        extracted.data(),
        null,
        null,
        extracted.model(),
        extracted.responseId(),
        extracted.usage(),
        clock.instant());
  }

  private KidExtraction refused(
      String productName, String isin, String fileName, KidExtractionResult.Refused refused) {
    log.warn(
        "KID data extraction from {} (ISIN {}) refused by the model: {}",
        fileName,
        isin,
        refused.refusal());
    return new KidExtraction(
        null,
        fileName,
        productName,
        isin,
        KidExtractionStatus.REFUSED,
        null,
        refused.refusal(),
        null,
        refused.model(),
        refused.responseId(),
        refused.usage(),
        clock.instant());
  }

  private KidExtraction failed(
      String productName,
      String isin,
      String fileName,
      @Nullable String errorMessage,
      @Nullable String model,
      @Nullable String responseId,
      @Nullable TokenUsage usage) {
    return new KidExtraction(
        null,
        fileName,
        productName,
        isin,
        KidExtractionStatus.FAILED,
        null,
        null,
        errorMessage == null ? "unknown error" : errorMessage,
        model,
        responseId,
        usage,
        clock.instant());
  }
}
