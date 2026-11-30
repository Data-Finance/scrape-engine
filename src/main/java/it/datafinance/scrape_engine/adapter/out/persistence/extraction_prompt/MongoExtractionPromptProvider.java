package it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt;

import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.config.ExtractionPromptProperties;
import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.document.ExtractionPromptDocument;
import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.mapper.ExtractionPromptDocumentMapper;
import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.repository.SpringDataExtractionPromptRepository;
import it.datafinance.scrape_engine.application.port.out.ExtractionPromptProvider;
import it.datafinance.scrape_engine.domain.model.ExtractionPrompt;
import it.datafinance.scrape_engine.domain.model.Issuer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mapping.MappingException;
import org.springframework.stereotype.Component;

/**
 * Reads the active prompt of an issuer from {@code extraction_prompts} on first use and keeps it
 * for the configured TTL. When Mongo has no usable prompt the bundled default is used (and cached
 * as well, so a broken store is not hit on every KID); it is always logged as an error or warning.
 * It never writes: seeding is up to {@link ExtractionPromptSeeder}.
 */
@Component
class MongoExtractionPromptProvider implements ExtractionPromptProvider {

  private static final Logger log = LoggerFactory.getLogger(MongoExtractionPromptProvider.class);

  private final SpringDataExtractionPromptRepository repository;
  private final ExtractionPromptDocumentMapper mapper;
  private final DefaultExtractionPrompts defaults;
  private final Duration cacheTtl;
  private final Clock clock;
  private final ConcurrentMap<Issuer, CachedPrompt> cache = new ConcurrentHashMap<>();

  MongoExtractionPromptProvider(
      SpringDataExtractionPromptRepository repository,
      ExtractionPromptDocumentMapper mapper,
      DefaultExtractionPrompts defaults,
      ExtractionPromptProperties properties,
      Clock clock) {
    this.repository = repository;
    this.mapper = mapper;
    this.defaults = defaults;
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
    CachedPrompt loaded = load(issuer, cached, now);
    cache.put(issuer, loaded);
    return loaded.prompt();
  }

  private CachedPrompt load(Issuer issuer, @Nullable CachedPrompt previous, Instant now) {
    try {
      Optional<ExtractionPromptDocument> document =
          repository.findFirstByIssuerAndActiveTrueOrderByVersionDesc(issuer.name());
      if (document.isEmpty()) {
        ExtractionPrompt fallback = defaults.forIssuer(issuer);
        log.error(
            "No active extraction prompt for {} in extraction_prompts; using the bundled default v{}."
                + " Insert or activate a prompt for this issuer.",
            issuer,
            fallback.version());
        return new CachedPrompt(fallback, now, false);
      }
      ExtractionPrompt prompt = mapper.toDomain(document.get());
      if (previous != null
          && previous.fromMongo()
          && previous.prompt().version() == prompt.version()) {
        log.debug("Using extraction prompt {} v{} from Mongo", issuer, prompt.version());
      } else {
        log.info("Using extraction prompt {} v{} from Mongo", issuer, prompt.version());
      }
      return new CachedPrompt(prompt, now, true);
    } catch (IllegalArgumentException | MappingException e) {
      ExtractionPrompt fallback = defaults.forIssuer(issuer);
      log.error(
          "The active extraction prompt of {} is invalid ({}); using the bundled default v{}",
          issuer,
          e.getMessage(),
          fallback.version());
      return new CachedPrompt(fallback, now, false);
    } catch (RuntimeException e) {
      ExtractionPrompt fallback = defaults.forIssuer(issuer);
      log.warn(
          "Cannot read extraction_prompts for {} ({}); using the bundled default v{}",
          issuer,
          e.toString(),
          fallback.version());
      log.debug("Reading extraction_prompts failed", e);
      return new CachedPrompt(fallback, now, false);
    }
  }

  private record CachedPrompt(ExtractionPrompt prompt, Instant loadedAt, boolean fromMongo) {

    boolean isFresh(Instant now, Duration ttl) {
      return loadedAt.plus(ttl).isAfter(now);
    }
  }
}
