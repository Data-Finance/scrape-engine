package it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.config.ExtractionPromptProperties;
import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.document.ExtractionPromptDocument;
import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.mapper.ExtractionPromptDocumentMapper;
import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.repository.SpringDataExtractionPromptRepository;
import it.datafinance.scrape_engine.domain.model.Issuer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.UncategorizedMongoDbException;

@ExtendWith(MockitoExtension.class)
class ExtractionPromptSeederTest {

  private static final Instant NOW = Instant.parse("2026-11-30T10:00:00Z");

  private final DefaultExtractionPrompts defaults = new DefaultExtractionPrompts();

  @Mock private SpringDataExtractionPromptRepository repository;

  private ExtractionPromptSeeder seeder(boolean seedOnStartup) {
    return new ExtractionPromptSeeder(
        repository,
        new ExtractionPromptDocumentMapper(),
        defaults,
        new ExtractionPromptProperties(Duration.ofMinutes(10), seedOnStartup),
        Clock.fixed(NOW, ZoneOffset.UTC));
  }

  private List<ExtractionPromptDocument> inserted(int times) {
    ArgumentCaptor<ExtractionPromptDocument> captor =
        ArgumentCaptor.forClass(ExtractionPromptDocument.class);
    then(repository).should(times(times)).insert(captor.capture());
    return captor.getAllValues();
  }

  @Test
  void should_insertActiveVersionOne_when_issuerHasNoDocuments() {
    given(repository.existsByIssuer(any())).willReturn(false);

    seeder(true).seedMissingPrompts();

    List<ExtractionPromptDocument> documents = inserted(Issuer.values().length);
    assertSoftly(softly -> {
      softly
          .assertThat(documents)
          .extracting(ExtractionPromptDocument::issuer)
          .containsExactlyInAnyOrder("EURIZON", "UNICREDIT");
      softly
          .assertThat(documents)
          .allSatisfy(document -> {
            softly.assertThat(document.id()).isNull();
            softly.assertThat(document.version()).isEqualTo(1);
            softly.assertThat(document.active()).isTrue();
            softly.assertThat(document.createdAt()).isEqualTo(NOW);
            softly.assertThat(document.updatedAt()).isNull();
          });
    });
  }

  @Test
  void should_satisfyValidatorShape_when_seedDocumentIsBuilt() {
    given(repository.existsByIssuer(any())).willReturn(false);

    seeder(true).seedMissingPrompts();

    assertSoftly(softly ->
        softly
            .assertThat(inserted(Issuer.values().length))
            .allSatisfy(document -> {
              softly.assertThat(document.issuer()).isIn("EURIZON", "UNICREDIT");
              softly.assertThat(document.model()).isNotBlank();
              softly.assertThat(document.systemPrompt()).isNotBlank();
              softly.assertThat(document.userPrompt()).isNotBlank();
              softly.assertThat(document.maxPages()).isBetween(1, 50);
              softly.assertThat(document.reasoningEffort()).isEqualTo("none");
              softly.assertThat(document.temperature()).isInstanceOf(Double.class).isEqualTo(0.0);
              softly.assertThat(document.maxOutputTokens()).isEqualTo(512);
              softly.assertThat(document.createdAt()).isNotNull();
            }));
  }

  @Test
  void should_notTouchIssuer_when_itAlreadyHasDocuments() {
    given(repository.existsByIssuer("EURIZON")).willReturn(true);
    given(repository.existsByIssuer("UNICREDIT")).willReturn(false);

    seeder(true).seedMissingPrompts();

    List<ExtractionPromptDocument> documents = inserted(1);
    assertSoftly(softly -> softly.assertThat(documents.get(0).issuer()).isEqualTo("UNICREDIT"));
  }

  @Test
  void should_seedOthers_when_oneInsertFails() {
    given(repository.existsByIssuer(any())).willReturn(false);
    given(repository.insert(any(ExtractionPromptDocument.class)))
        .willThrow(new UncategorizedMongoDbException("validation", new RuntimeException("x")))
        .willAnswer(call -> call.getArgument(0));

    seeder(true).seedMissingPrompts();

    inserted(Issuer.values().length);
  }

  @Test
  void should_notThrow_when_insertHitsDuplicateKey() {
    given(repository.existsByIssuer(any())).willReturn(false);
    given(repository.insert(any(ExtractionPromptDocument.class)))
        .willThrow(new DuplicateKeyException("duplicate"));

    assertSoftly(softly ->
        softly.assertThatCode(() -> seeder(true).seedMissingPrompts()).doesNotThrowAnyException());
  }

  @Test
  void should_notThrow_when_mongoIsUnreachable() {
    given(repository.existsByIssuer(any()))
        .willThrow(new UncategorizedMongoDbException("down", new RuntimeException("down")));

    assertSoftly(softly ->
        softly.assertThatCode(() -> seeder(true).seedMissingPrompts()).doesNotThrowAnyException());
    then(repository).should(never()).insert(any(ExtractionPromptDocument.class));
  }

  @Test
  void should_doNothing_when_seedingIsDisabled() {
    seeder(false).seedMissingPrompts();

    then(repository).shouldHaveNoInteractions();
  }
}
