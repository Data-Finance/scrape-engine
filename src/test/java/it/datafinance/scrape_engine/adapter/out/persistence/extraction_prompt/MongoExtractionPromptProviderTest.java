package it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt;

import static it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.ExtractionPromptTestSupport.document;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.times;

import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.config.ExtractionPromptProperties;
import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.document.ExtractionPromptDocument;
import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.mapper.ExtractionPromptDocumentMapper;
import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.repository.SpringDataExtractionPromptRepository;
import it.datafinance.scrape_engine.domain.model.ExtractionPrompt;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.support.MutableClock;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mapping.MappingException;
import org.springframework.data.mongodb.UncategorizedMongoDbException;

@ExtendWith(MockitoExtension.class)
class MongoExtractionPromptProviderTest {

  private static final Duration TTL = Duration.ofMinutes(10);

  private final DefaultExtractionPrompts defaults = new DefaultExtractionPrompts();
  private final MutableClock clock = new MutableClock(Instant.parse("2026-11-30T10:00:00Z"));

  @Mock private SpringDataExtractionPromptRepository repository;

  private MongoExtractionPromptProvider provider;

  @BeforeEach
  void setUp() {
    provider = providerWithTtl(TTL);
  }

  private MongoExtractionPromptProvider providerWithTtl(Duration ttl) {
    return new MongoExtractionPromptProvider(
        repository,
        new ExtractionPromptDocumentMapper(),
        defaults,
        new ExtractionPromptProperties(ttl, true),
        clock);
  }

  private void givenActive(Issuer issuer, ExtractionPromptDocument document) {
    given(repository.findFirstByIssuerAndActiveTrueOrderByVersionDesc(issuer.name()))
        .willReturn(Optional.of(document));
  }

  @Test
  void should_returnMongoPrompt_when_issuerHasActiveOne() {
    givenActive(Issuer.UNICREDIT, document(Issuer.UNICREDIT, 3));

    ExtractionPrompt prompt = provider.activePrompt(Issuer.UNICREDIT);

    assertSoftly(softly -> {
      softly.assertThat(prompt.issuer()).isEqualTo(Issuer.UNICREDIT);
      softly.assertThat(prompt.version()).isEqualTo(3);
      softly.assertThat(prompt.model()).isEqualTo("gpt-mongo");
      softly.assertThat(prompt.reasoningEffort()).isEqualTo("low");
      softly.assertThat(prompt.temperature()).isEqualByComparingTo(new BigDecimal("0.5"));
      softly.assertThat(prompt.maxOutputTokens()).isEqualTo(700);
      softly.assertThat(prompt.systemPrompt()).isEqualTo("system from mongo UNICREDIT");
      softly.assertThat(prompt.userPrompt()).isEqualTo("user from mongo UNICREDIT");
      softly.assertThat(prompt.maxPages()).isEqualTo(2);
    });
  }

  @Test
  void should_readMongoOnce_when_calledWithinTtl() {
    givenActive(Issuer.EURIZON, document(Issuer.EURIZON, 2));

    provider.activePrompt(Issuer.EURIZON);
    clock.advance(TTL.minusSeconds(1));
    ExtractionPrompt prompt = provider.activePrompt(Issuer.EURIZON);

    assertSoftly(softly -> softly.assertThat(prompt.version()).isEqualTo(2));
    then(repository).should(times(1)).findFirstByIssuerAndActiveTrueOrderByVersionDesc("EURIZON");
  }

  @Test
  void should_reloadPrompt_when_ttlExpired() {
    given(repository.findFirstByIssuerAndActiveTrueOrderByVersionDesc("EURIZON"))
        .willReturn(Optional.of(document(Issuer.EURIZON, 2)))
        .willReturn(Optional.of(document(Issuer.EURIZON, 3)));

    ExtractionPrompt first = provider.activePrompt(Issuer.EURIZON);
    clock.advance(TTL);
    ExtractionPrompt second = provider.activePrompt(Issuer.EURIZON);

    assertSoftly(softly -> {
      softly.assertThat(first.version()).isEqualTo(2);
      softly.assertThat(second.version()).isEqualTo(3);
    });
  }

  @Test
  void should_queryEveryTime_when_ttlIsZero() {
    MongoExtractionPromptProvider uncached = providerWithTtl(Duration.ZERO);
    givenActive(Issuer.EURIZON, document(Issuer.EURIZON, 2));

    uncached.activePrompt(Issuer.EURIZON);
    uncached.activePrompt(Issuer.EURIZON);

    then(repository).should(times(2)).findFirstByIssuerAndActiveTrueOrderByVersionDesc("EURIZON");
  }

  @Test
  void should_cachePerIssuer_when_askedForDifferentIssuers() {
    givenActive(Issuer.EURIZON, document(Issuer.EURIZON, 2));
    givenActive(Issuer.UNICREDIT, document(Issuer.UNICREDIT, 5));

    ExtractionPrompt eurizon = provider.activePrompt(Issuer.EURIZON);
    ExtractionPrompt unicredit = provider.activePrompt(Issuer.UNICREDIT);

    assertSoftly(softly -> {
      softly.assertThat(eurizon.version()).isEqualTo(2);
      softly.assertThat(unicredit.version()).isEqualTo(5);
    });
  }

  @Test
  void should_returnBundledDefault_when_noActivePrompt() {
    given(repository.findFirstByIssuerAndActiveTrueOrderByVersionDesc("UNICREDIT"))
        .willReturn(Optional.empty());

    ExtractionPrompt prompt = provider.activePrompt(Issuer.UNICREDIT);

    assertSoftly(
        softly -> softly.assertThat(prompt).isEqualTo(defaults.forIssuer(Issuer.UNICREDIT)));
  }

  @Test
  void should_returnAndCacheBundledDefault_when_mongoIsUnreadable() {
    given(repository.findFirstByIssuerAndActiveTrueOrderByVersionDesc("EURIZON"))
        .willThrow(new UncategorizedMongoDbException("down", new RuntimeException("down")));

    ExtractionPrompt first = provider.activePrompt(Issuer.EURIZON);
    ExtractionPrompt second = provider.activePrompt(Issuer.EURIZON);

    assertSoftly(softly -> {
      softly.assertThat(first).isEqualTo(defaults.forIssuer(Issuer.EURIZON));
      softly.assertThat(second).isEqualTo(first);
    });
    then(repository).should(times(1)).findFirstByIssuerAndActiveTrueOrderByVersionDesc("EURIZON");
  }

  @Test
  void should_returnBundledDefault_when_storedDocumentIsInvalid() {
    ExtractionPromptDocument valid = document(Issuer.EURIZON, 2);
    ExtractionPromptDocument invalid =
        new ExtractionPromptDocument(
            valid.id(),
            valid.issuer(),
            valid.version(),
            true,
            valid.model(),
            null,
            null,
            null,
            " ",
            valid.userPrompt(),
            valid.maxPages(),
            null,
            valid.createdAt(),
            null);
    givenActive(Issuer.EURIZON, invalid);

    ExtractionPrompt prompt = provider.activePrompt(Issuer.EURIZON);

    assertSoftly(softly -> softly.assertThat(prompt).isEqualTo(defaults.forIssuer(Issuer.EURIZON)));
  }

  @Test
  void should_returnBundledDefault_when_storedDocumentCannotBeMapped() {
    given(repository.findFirstByIssuerAndActiveTrueOrderByVersionDesc("EURIZON"))
        .willThrow(new MappingException("missing fields"));

    ExtractionPrompt prompt = provider.activePrompt(Issuer.EURIZON);

    assertSoftly(softly -> softly.assertThat(prompt).isEqualTo(defaults.forIssuer(Issuer.EURIZON)));
  }

  @Test
  void should_neverWrite_when_loadingPrompt() {
    given(repository.findFirstByIssuerAndActiveTrueOrderByVersionDesc("EURIZON"))
        .willReturn(Optional.empty());

    provider.activePrompt(Issuer.EURIZON);

    then(repository).should(times(0)).insert(any(ExtractionPromptDocument.class));
    then(repository).should(times(0)).save(any(ExtractionPromptDocument.class));
  }
}
