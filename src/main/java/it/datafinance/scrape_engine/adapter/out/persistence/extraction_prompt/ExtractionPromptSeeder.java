package it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt;

import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.config.ExtractionPromptProperties;
import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.mapper.ExtractionPromptDocumentMapper;
import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.repository.SpringDataExtractionPromptRepository;
import it.datafinance.scrape_engine.domain.model.ExtractionPrompt;
import it.datafinance.scrape_engine.domain.model.Issuer;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

/**
 * At startup, inserts the bundled default prompt as version 1 (active) for every issuer that has no
 * document in {@code extraction_prompts}. It never touches existing documents, never creates
 * indexes (the Mongo init script owns the validator and the indexes) and never fails the startup.
 */
@Component
class ExtractionPromptSeeder {

  private static final Logger log = LoggerFactory.getLogger(ExtractionPromptSeeder.class);

  private final SpringDataExtractionPromptRepository repository;
  private final ExtractionPromptDocumentMapper mapper;
  private final DefaultExtractionPrompts defaults;
  private final ExtractionPromptProperties properties;
  private final Clock clock;

  ExtractionPromptSeeder(
      SpringDataExtractionPromptRepository repository,
      ExtractionPromptDocumentMapper mapper,
      DefaultExtractionPrompts defaults,
      ExtractionPromptProperties properties,
      Clock clock) {
    this.repository = repository;
    this.mapper = mapper;
    this.defaults = defaults;
    this.properties = properties;
    this.clock = clock;
  }

  @EventListener(ApplicationReadyEvent.class)
  void seedMissingPrompts() {
    if (!properties.seedOnStartup()) {
      log.debug("Seeding of the extraction prompts is disabled");
      return;
    }
    for (Issuer issuer : Issuer.values()) {
      seed(issuer);
    }
  }

  private void seed(Issuer issuer) {
    try {
      if (repository.existsByIssuer(issuer.name())) {
        log.debug("Extraction prompts of {} already exist, not seeding", issuer);
        return;
      }
      ExtractionPrompt prompt = defaults.forIssuer(issuer);
      repository.insert(mapper.toSeedDocument(prompt, clock.instant()));
      log.info("Seeded the bundled default extraction prompt v{} for {}", prompt.version(), issuer);
    } catch (DuplicateKeyException e) {
      log.debug("Extraction prompt of {} was seeded concurrently", issuer);
    } catch (RuntimeException e) {
      log.error("Cannot seed the extraction prompt of {}", issuer, e);
    }
  }
}
