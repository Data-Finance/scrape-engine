package it.datafinance.scrape_engine.application.service;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import it.datafinance.scrape_engine.application.exception.ExtractionPromptUnavailableException;
import it.datafinance.scrape_engine.application.exception.KidExtractionException;
import it.datafinance.scrape_engine.application.port.out.ExtractionPromptProvider;
import it.datafinance.scrape_engine.application.port.out.KidDataExtractor;
import it.datafinance.scrape_engine.application.port.out.KidExtractionRepository;
import it.datafinance.scrape_engine.application.port.out.KidExtractionResult;
import it.datafinance.scrape_engine.domain.model.ExtractionPrompt;
import it.datafinance.scrape_engine.domain.model.Issuer;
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
  private static final ExtractionPrompt PROMPT =
      new ExtractionPrompt(Issuer.UNICREDIT, 4, "gpt-6-luna", null, null, null, "s", "u", 3);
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

  @Mock private ExtractionPromptProvider promptProvider;
  @Mock private KidDataExtractor extractor;
  @Mock private KidExtractionRepository repository;

  private KidExtractionService service;

  @BeforeEach
  void setUp() {
    service =
        new KidExtractionService(
            promptProvider, extractor, repository, Clock.fixed(NOW, ZoneOffset.UTC));
    given(repository.save(any())).willAnswer(call -> call.getArgument(0));
  }

  private KidExtraction savedExtraction() {
    ArgumentCaptor<KidExtraction> captor = ArgumentCaptor.forClass(KidExtraction.class);
    then(repository).should().save(captor.capture());
    return captor.getValue();
  }

  private void givenPromptAndAnswer(KidExtractionResult result) {
    given(promptProvider.activePrompt(Issuer.UNICREDIT)).willReturn(PROMPT);
    given(extractor.extract(PROMPT, "f.pdf", PDF)).willReturn(result);
  }

  private KidExtraction extract() {
    return service.extract(Issuer.UNICREDIT, "Fund", "IT0005506610", "f.pdf", PDF);
  }

  @Test
  void should_passActivePromptOfIssuerToExtractor_when_extracting() {
    givenPromptAndAnswer(new KidExtractionResult.Extracted(DATA, "{}", "m", "r", null));

    extract();

    then(extractor).should().extract(PROMPT, "f.pdf", PDF);
  }

  @Test
  void should_storeIssuerAndPromptVersion_when_extractionSucceeds() {
    givenPromptAndAnswer(
        new KidExtractionResult.Extracted(DATA, "{}", "gpt-6-luna", "resp_abc", USAGE));

    KidExtraction result = extract();

    KidExtraction saved = savedExtraction();
    assertSoftly(softly -> {
      softly.assertThat(result).isSameAs(saved);
      softly.assertThat(saved.status()).isEqualTo(KidExtractionStatus.SUCCESS);
      softly.assertThat(saved.issuer()).isEqualTo(Issuer.UNICREDIT);
      softly.assertThat(saved.promptVersion()).isEqualTo(4);
      softly.assertThat(saved.data()).isEqualTo(DATA);
      softly.assertThat(saved.fileName()).isEqualTo("f.pdf");
      softly.assertThat(saved.productName()).isEqualTo("Fund");
      softly.assertThat(saved.scrapedIsin()).isEqualTo("IT0005506610");
      softly.assertThat(saved.model()).isEqualTo("gpt-6-luna");
      softly.assertThat(saved.responseId()).isEqualTo("resp_abc");
      softly.assertThat(saved.usage()).isEqualTo(USAGE);
      softly.assertThat(saved.extractedAt()).isEqualTo(NOW);
    });
  }

  @Test
  void should_keepSuccess_when_isinDiffersFromScrapedOne() {
    givenPromptAndAnswer(new KidExtractionResult.Extracted(DATA, "{}", "m", "r", null));

    KidExtraction result = service.extract(Issuer.UNICREDIT, "Fund", "LU0000000000", "f.pdf", PDF);

    assertSoftly(
        softly -> softly.assertThat(result.status()).isEqualTo(KidExtractionStatus.SUCCESS));
  }

  @Test
  void should_storeRefusedWithIssuer_when_modelRefuses() {
    givenPromptAndAnswer(
        new KidExtractionResult.Refused("I can't help", "gpt-6-luna", "resp_1", USAGE));

    KidExtraction result = extract();

    assertSoftly(softly -> {
      softly.assertThat(result.status()).isEqualTo(KidExtractionStatus.REFUSED);
      softly.assertThat(result.issuer()).isEqualTo(Issuer.UNICREDIT);
      softly.assertThat(result.promptVersion()).isEqualTo(4);
      softly.assertThat(result.refusal()).isEqualTo("I can't help");
      softly.assertThat(result.data()).isNull();
      softly.assertThat(result.responseId()).isEqualTo("resp_1");
      softly.assertThat(result.model()).isEqualTo("gpt-6-luna");
      softly.assertThat(result.usage()).isEqualTo(USAGE);
      softly.assertThat(result.extractedAt()).isEqualTo(NOW);
    });
  }

  @Test
  void should_storeFailedWithPromptVersion_when_extractorThrows() {
    given(promptProvider.activePrompt(Issuer.UNICREDIT)).willReturn(PROMPT);
    given(extractor.extract(PROMPT, "f.pdf", PDF))
        .willThrow(new KidExtractionException("incomplete", "resp_2", "gpt-6-luna", USAGE));

    KidExtraction result = extract();

    assertSoftly(softly -> {
      softly.assertThat(result.status()).isEqualTo(KidExtractionStatus.FAILED);
      softly.assertThat(result.issuer()).isEqualTo(Issuer.UNICREDIT);
      softly.assertThat(result.promptVersion()).isEqualTo(4);
      softly.assertThat(result.errorMessage()).isEqualTo("incomplete");
      softly.assertThat(result.responseId()).isEqualTo("resp_2");
      softly.assertThat(result.model()).isEqualTo("gpt-6-luna");
      softly.assertThat(result.usage()).isEqualTo(USAGE);
      softly.assertThat(result.extractedAt()).isEqualTo(NOW);
    });
  }

  @Test
  void should_storeFailedWithPromptVersion_when_extractorThrowsUnexpectedException() {
    given(promptProvider.activePrompt(Issuer.UNICREDIT)).willReturn(PROMPT);
    given(extractor.extract(PROMPT, "f.pdf", PDF)).willThrow(new IllegalStateException("boom"));

    KidExtraction result = extract();

    assertSoftly(softly -> {
      softly.assertThat(result.status()).isEqualTo(KidExtractionStatus.FAILED);
      softly.assertThat(result.promptVersion()).isEqualTo(4);
      softly.assertThat(result.errorMessage()).contains("IllegalStateException", "boom");
      softly.assertThat(result.responseId()).isNull();
      softly.assertThat(result.usage()).isNull();
    });
  }

  @Test
  void should_storeFailedWithoutPromptVersion_when_promptResolutionFails() {
    given(promptProvider.activePrompt(Issuer.UNICREDIT))
        .willThrow(new IllegalStateException("no prompt"));

    KidExtraction result = extract();

    assertSoftly(softly -> {
      softly.assertThat(result.status()).isEqualTo(KidExtractionStatus.FAILED);
      softly.assertThat(result.issuer()).isEqualTo(Issuer.UNICREDIT);
      softly.assertThat(result.promptVersion()).isNull();
      softly.assertThat(result.errorMessage()).contains("no prompt");
    });
    then(extractor).shouldHaveNoInteractions();
  }

  @Test
  void should_storeFailedWithoutCallingModel_when_issuerHasNoPrompt() {
    given(promptProvider.activePrompt(Issuer.UNICREDIT))
        .willThrow(
            new ExtractionPromptUnavailableException(
                "No active extraction prompt for UNICREDIT in extraction_prompts"));

    KidExtraction result = extract();

    assertSoftly(softly -> {
      softly.assertThat(result.status()).isEqualTo(KidExtractionStatus.FAILED);
      softly.assertThat(result.promptVersion()).isNull();
      softly
          .assertThat(result.errorMessage())
          .contains("No active extraction prompt for UNICREDIT");
      softly.assertThat(result.model()).isNull();
    });
    then(extractor).shouldHaveNoInteractions();
  }

  @Test
  void should_propagate_when_repositoryFails() {
    givenPromptAndAnswer(new KidExtractionResult.Extracted(DATA, "{}", "m", "r", null));
    given(repository.save(any())).willThrow(new IllegalStateException("db down"));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(this::extract)
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("db down"));
  }
}
