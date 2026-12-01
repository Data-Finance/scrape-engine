package it.datafinance.scrape_engine.adapter.out.persistence.product;

import static it.datafinance.scrape_engine.adapter.out.persistence.product.document.ProductDocument.*;

import it.datafinance.scrape_engine.adapter.out.persistence.product.document.ProductDocument;
import it.datafinance.scrape_engine.adapter.out.persistence.product.mapper.ProductDocumentMapper;
import it.datafinance.scrape_engine.application.port.out.ProductRepository;
import it.datafinance.scrape_engine.domain.model.CatalogProduct;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.Product;
import it.datafinance.scrape_engine.domain.model.ProductScrape;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Updates {@code products} field by field, so events applied again or out of step with each other
 * never overwrite newer data: the update time only moves forward.
 */
@Component
class MongoProductRepository implements ProductRepository {

  private final MongoOperations mongo;
  private final ProductDocumentMapper mapper;

  MongoProductRepository(MongoOperations mongo, ProductDocumentMapper mapper) {
    this.mongo = mongo;
    this.mapper = mapper;
  }

  @Override
  public void markListed(Product product, String runId, Instant listedAt) {
    Update update =
        new Update()
            .set(NAME, product.name())
            .set(KID_URL, product.kidUrl().toString())
            .set(ACTIVE, true)
            .set(LAST_LISTED_AT, listedAt)
            .set(LAST_LISTED_RUN_ID, runId)
            .max(UPDATED_AT, listedAt)
            .setOnInsert(FIRST_SEEN_AT, listedAt);
    if (product.sourceId() != null) {
      update.set(SOURCE_ID, product.sourceId());
    } else {
      update.unset(SOURCE_ID);
    }
    mongo.upsert(byIssuerAndIsin(product.issuer(), product.isin()), update, ProductDocument.class);
  }

  @Override
  public boolean recordScrape(Issuer issuer, String isin, ProductScrape scrape) {
    Update update =
        new Update()
            .set(LAST_SCRAPE_STATUS, scrape.status().name())
            .set(LAST_SCRAPE_RUN_ID, scrape.runId())
            .set(LAST_SCRAPE_SCRAPED_AT, scrape.scrapedAt())
            .max(UPDATED_AT, scrape.scrapedAt());
    setOrUnset(update, LAST_SCRAPE_ERROR_MESSAGE, scrape.errorMessage());
    setOrUnset(update, LAST_SCRAPE_EXTRACTION_ID, scrape.extractionId());
    return mongo
            .updateFirst(byIssuerAndIsin(issuer, isin), update, ProductDocument.class)
            .getMatchedCount()
        > 0;
  }

  @Override
  public long countActive(Issuer issuer) {
    return mongo.count(
        Query.query(Criteria.where(ISSUER).is(issuer.name()).and(ACTIVE).is(true)),
        ProductDocument.class);
  }

  @Override
  public long countActiveListedBefore(Issuer issuer, Instant listedAt) {
    return mongo.count(activeListedBefore(issuer, listedAt), ProductDocument.class);
  }

  @Override
  public long deactivateListedBefore(Issuer issuer, Instant listedAt) {
    return mongo
        .updateMulti(
            activeListedBefore(issuer, listedAt),
            new Update().set(ACTIVE, false).max(UPDATED_AT, listedAt),
            ProductDocument.class)
        .getModifiedCount();
  }

  @Override
  public List<CatalogProduct> findByIssuerAndIsins(Issuer issuer, Collection<String> isins) {
    if (isins.isEmpty()) {
      return List.of();
    }
    return mongo
        .find(
            Query.query(Criteria.where(ISSUER).is(issuer.name()).and(ISIN).in(isins)),
            ProductDocument.class)
        .stream()
        .map(mapper::toDomain)
        .toList();
  }

  @Override
  public Optional<CatalogProduct> find(Issuer issuer, String isin) {
    return Optional.ofNullable(mongo.findOne(byIssuerAndIsin(issuer, isin), ProductDocument.class))
        .map(mapper::toDomain);
  }

  private static void setOrUnset(
      Update update, String key, @org.jspecify.annotations.Nullable String value) {
    if (value != null) {
      update.set(key, value);
    } else {
      update.unset(key);
    }
  }

  private static Query activeListedBefore(Issuer issuer, Instant listedAt) {
    return Query.query(
        Criteria.where(ISSUER)
            .is(issuer.name())
            .and(ACTIVE)
            .is(true)
            .and(LAST_LISTED_AT)
            .lt(listedAt));
  }

  private static Query byIssuerAndIsin(Issuer issuer, String isin) {
    return Query.query(Criteria.where(ISSUER).is(issuer.name()).and(ISIN).is(isin));
  }
}
