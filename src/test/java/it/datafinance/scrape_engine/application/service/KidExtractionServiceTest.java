package it.datafinance.scrape_engine.application.service;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import it.datafinance.scrape_engine.application.exception.KidExtractionException;
import it.datafinance.scrape_engine.application.port.out.KidDataExtractor;
import it.datafinance.scrape_engine.application.port.out.KidExtractionRepository;
import it.datafinance.scrape_engine.application.port.out.KidExtractionResult;
import it.datafinance.scrape_engine.domain.model.KidData;
import it.datafinance.scrape_engine.domain.model.KidExtraction;
import it.datafinance.scrape_engine.domain.model.KidExtractionStatus;
import it.datafinance.scrape_engine.domain.model.TokenUsage;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class KidExtractionServiceTest {

  private static final Instant NOW = Instant.parse("2026-11-28T10:00:00Z");
  private static final byte[] PDF = "%PDF".getBytes();
  private static final TokenUsage USAGE = new TokenUsage(5210, 120, 5330);
  private static final KidData DATA =
      new KidData(
          "Eurizon Investo Smart 10",
          LocalDate.parse("2026-02-14"),
          "IT0005506610",
          3,
          5,
          BigDecimal.ZERO,
          BigDecimal.ZERO,
          new BigDecimal("1.52"),
          new BigDecimal("0.1"));

  @Mock private KidDataExtractor extractor;
  @Mock private KidExtractionRepository repository;

  private KidExtractionService service;

  @BeforeEach
  void setUp() {
    service = new KidExtractionService(extractor, repository, Clock.fixed(NOW, ZoneOffset.UTC));
    given(repository.save(any())).willAnswer(call -> call.getArgument(0));
  }

  private KidExtraction savedExtraction() {
    ArgumentCaptor<KidExtraction> captor = ArgumentCaptor.forClass(KidExtraction.class);
    then(repository).should().save(captor.capture());
    return captor.getValue();
  }

  @Test
  void should_saveSuccessRecord_when_extractionSucceeds() {
    given(extractor.extract("f.pdf", PDF))
        .willReturn(new KidExtractionResult.Extracted(DATA, "{}", "gpt-6-luna", "resp_abc", USAGE));

    KidExtraction result =
        service.extract("Eurizon Investo Smart 10", "IT0005506610", "f.pdf", PDF);

    KidExtraction saved = savedExtraction();
    assertSoftly(softly -> {
      softly.assertThat(result).isSameAs(saved);
      softly.assertThat(saved.status()).isEqualTo(KidExtractionStatus.SUCCESS);
      softly.assertThat(saved.data()).isEqualTo(DATA);
      softly.assertThat(saved.fileName()).isEqualTo("f.pdf");
      softly.assertThat(saved.productName()).isEqualTo("Eurizon Investo Smart 10");
      softly.assertThat(saved.scrapedIsin()).isEqualTo("IT0005506610");
      softly.assertThat(saved.model()).isEqualTo("gpt-6-luna");
      softly.assertThat(saved.responseId()).isEqualTo("resp_abc");
      softly.assertThat(saved.usage()).isEqualTo(USAGE);
      softly.assertThat(saved.extractedAt()).isEqualTo(NOW);
    });
  }

  @Test
  void should_keepSuccess_when_isinDiffersFromScrapedOne() {
    given(extractor.extract("f.pdf", PDF))
        .willReturn(new KidExtractionResult.Extracted(DATA, "{}", "m", "r", null));

    KidExtraction result = service.extract("Fund", "LU0000000000", "f.pdf", PDF);

    assertSoftly(
        softly -> softly.assertThat(result.status()).isEqualTo(KidExtractionStatus.SUCCESS));
  }

  @Test
  void should_saveRefusedRecord_when_modelRefuses() {
    given(extractor.extract("f.pdf", PDF))
        .willReturn(new KidExtractionResult.Refused("I can't help", "gpt-6-luna", "resp_1", USAGE));

    KidExtraction result = service.extract("Fund", "IT0005506610", "f.pdf", PDF);

    assertSoftly(softly -> {
      softly.assertThat(result.status()).isEqualTo(KidExtractionStatus.REFUSED);
      softly.assertThat(result.refusal()).isEqualTo("I can't help");
      softly.assertThat(result.data()).isNull();
      softly.assertThat(result.responseId()).isEqualTo("resp_1");
      softly.assertThat(result.model()).isEqualTo("gpt-6-luna");
      softly.assertThat(result.usage()).isEqualTo(USAGE);
      softly.assertThat(result.extractedAt()).isEqualTo(NOW);
    });
  }

  @Test
  void should_saveFailedRecordWithMetadata_when_extractorThrowsKidExtractionException() {
    given(extractor.extract("f.pdf", PDF))
        .willThrow(new KidExtractionException("incomplete", "resp_2", "gpt-6-luna", USAGE));

    KidExtraction result = service.extract("Fund", "IT0005506610", "f.pdf", PDF);

    assertSoftly(softly -> {
      softly.assertThat(result.status()).isEqualTo(KidExtractionStatus.FAILED);
      softly.assertThat(result.errorMessage()).isEqualTo("incomplete");
      softly.assertThat(result.responseId()).isEqualTo("resp_2");
      softly.assertThat(result.model()).isEqualTo("gpt-6-luna");
      softly.assertThat(result.usage()).isEqualTo(USAGE);
      softly.assertThat(result.extractedAt()).isEqualTo(NOW);
    });
  }

  @Test
  void should_saveFailedRecord_when_extractorThrowsUnexpectedException() {
    given(extractor.extract("f.pdf", PDF)).willThrow(new IllegalStateException("boom"));

    KidExtraction result = service.extract("Fund", "IT0005506610", "f.pdf", PDF);

    assertSoftly(softly -> {
      softly.assertThat(result.status()).isEqualTo(KidExtractionStatus.FAILED);
      softly.assertThat(result.errorMessage()).contains("IllegalStateException", "boom");
      softly.assertThat(result.responseId()).isNull();
      softly.assertThat(result.usage()).isNull();
    });
  }

  @Test
  void should_propagate_when_repositoryFails() {
    given(extractor.extract("f.pdf", PDF))
        .willReturn(new KidExtractionResult.Extracted(DATA, "{}", "m", "r", null));
    given(repository.save(any())).willThrow(new IllegalStateException("db down"));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> service.extract("Fund", "IT0005506610", "f.pdf", PDF))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("db down"));
  }
}
