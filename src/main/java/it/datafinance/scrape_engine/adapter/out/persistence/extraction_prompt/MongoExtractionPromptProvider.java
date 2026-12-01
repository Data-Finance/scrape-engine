package it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt;

import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.config.ExtractionPromptProperties;
import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.document.ExtractionPromptDocument;
import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.mapper.ExtractionPromptDocumentMapper;
import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.repository.SpringDataExtractionPromptRepository;
import it.datafinance.scrape_engine.application.exception.ExtractionPromptUnavailableException;
import it.datafinance.scrape_engine.application.port.out.ExtractionPromptProvider;
import it.datafinance.scrape_engine.domain.model.ExtractionPrompt;
import it.datafinance.scrape_engine.domain.model.Issuer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mapping.MappingException;
import org.springframework.stereotype.Component;

/**
 * Reads the active prompt of an issuer from {@code extraction_prompts} (the only source of prompts)
 * and keeps it for the configured TTL. Only prompts read successfully are cached: when there is no
 * usable prompt the call fails, and the next one asks Mongo again.
 */
@Component
class MongoExtractionPromptProvider implements ExtractionPromptProvider {

  private static final Logger log = LoggerFactory.getLogger(MongoExtractionPromptProvider.class);

  private final SpringDataExtractionPromptRepository repository;
  private final ExtractionPromptDocumentMapper mapper;
  private final Duration cacheTtl;
  private final Clock clock;
  private final ConcurrentMap<Issuer, CachedPrompt> cache = new ConcurrentHashMap<>();

  MongoExtractionPromptProvider(
      SpringDataExtractionPromptRepository repository,
      ExtractionPromptDocumentMapper mapper,
      ExtractionPromptProperties properties,
      Clock clock) {
    this.repository = repository;
    this.mapper = mapper;
    this.cacheTtl = properties.cacheTtl();
    this.clock = clock;
  }

  @Override
  public ExtractionPrompt activePrompt(Issuer issuer) {
    Instant now = clock.instant();
    CachedPrompt cached = cache.get(issuer);
    if (cached != null && cached.isFresh(now, cacheTtl)) {
      return cached.prompt();
    }
    ExtractionPrompt prompt = load(issuer, cached);
    cache.put(issuer, new CachedPrompt(prompt, now));
    return prompt;
  }

  private ExtractionPrompt load(Issuer issuer, @Nullable CachedPrompt previous) {
    ExtractionPromptDocument document;
    try {
      document =
          repository
              .findFirstByIssuerAndActiveTrueOrderByVersionDesc(issuer.name())
              .orElseThrow(() ->
                  unavailable(
                      "No active extraction prompt for "
                          + issuer
                          + " in extraction_prompts: insert or activate one",
                      null));
    } catch (MappingException e) {
      throw unavailable("The active extraction prompt of " + issuer + " is invalid", e);
    } catch (ExtractionPromptUnavailableException e) {
      throw e;
    } catch (RuntimeException e) {
      throw unavailable("Cannot read extraction_prompts for " + issuer, e);
    }
    ExtractionPrompt prompt;
    try {
      prompt = mapper.toDomain(document);
    } catch (IllegalArgumentException e) {
      throw unavailable("The active extraction prompt of " + issuer + " is invalid", e);
    }
    if (previous != null && previous.prompt().version() == prompt.version()) {
      log.debug("Using extraction prompt {} v{} from Mongo", issuer, prompt.version());
    } else {
      log.info("Using extraction prompt {} v{} from Mongo", issuer, prompt.version());
    }
    return prompt;
  }

  private static ExtractionPromptUnavailableException unavailable(
      String message, @Nullable Throwable cause) {
    String full = cause == null ? message : message + " (" + cause.getMessage() + ")";
    log.error(full);
    return cause == null
        ? new ExtractionPromptUnavailableException(full)
        : new ExtractionPromptUnavailableException(full, cause);
  }

  private record CachedPrompt(ExtractionPrompt prompt, Instant loadedAt) {

    boolean isFresh(Instant now, Duration ttl) {
      return loadedAt.plus(ttl).isAfter(now);
    }
  }
}
