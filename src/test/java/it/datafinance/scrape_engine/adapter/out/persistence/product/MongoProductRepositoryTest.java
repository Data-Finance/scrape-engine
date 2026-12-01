package it.datafinance.scrape_engine.adapter.out.persistence.product;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import com.mongodb.client.result.UpdateResult;
import it.datafinance.scrape_engine.adapter.out.persistence.product.document.ProductDocument;
import it.datafinance.scrape_engine.adapter.out.persistence.product.mapper.ProductDocumentMapper;
import it.datafinance.scrape_engine.domain.model.CatalogProduct;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.Product;
import it.datafinance.scrape_engine.domain.model.ProductScrape;
import it.datafinance.scrape_engine.domain.model.ProductScrapeStatus;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

@ExtendWith(MockitoExtension.class)
class MongoProductRepositoryTest {

  private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");

  @Mock private MongoOperations mongo;

  private MongoProductRepository repository() {
    return new MongoProductRepository(mongo, new ProductDocumentMapper());
  }

  private static Product product(String sourceId) {
    return new Product(
        Issuer.UNICREDIT, "LU3059551591", "Fund U", URI.create("https://k/u.pdf"), sourceId);
  }

  private Update capturedUpdate(Query[] queryOut) {
    ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
    ArgumentCaptor<Update> update = ArgumentCaptor.forClass(Update.class);
    then(mongo)
        .should()
        .upsert(
            query.capture(),
            update.capture(),
            org.mockito.ArgumentMatchers.eq(ProductDocument.class));
    queryOut[0] = query.getValue();
    return update.getValue();
  }

  @Test
  void should_upsertActiveWithMaxUpdatedAtAndFirstSeenOnInsert_when_markingListed() {
    repository().markListed(product("42"), "run", NOW);

    Query[] query = new Query[1];
    Document update = capturedUpdate(query).getUpdateObject();
    assertSoftly(softly -> {
      softly
          .assertThat(query[0].getQueryObject())
          .isEqualTo(new Document("issuer", "UNICREDIT").append("isin", "LU3059551591"));
      softly
          .assertThat(update.get("$set"))
          .isEqualTo(
              new Document("name", "Fund U")
                  .append("kidUrl", "https://k/u.pdf")
                  .append("active", true)
                  .append("lastListedAt", NOW)
                  .append("lastListedRunId", "run")
                  .append("sourceId", "42"));
      softly.assertThat(update.get("$max")).isEqualTo(new Document("updatedAt", NOW));
      softly.assertThat(update.get("$setOnInsert")).isEqualTo(new Document("firstSeenAt", NOW));
    });
  }

  @Test
  void should_unsetSourceId_when_productHasNone() {
    repository().markListed(product(null), "run", NOW);

    Document update = capturedUpdate(new Query[1]).getUpdateObject();
    assertSoftly(softly -> {
      softly.assertThat((Document) update.get("$set")).doesNotContainKey("sourceId");
      softly.assertThat(update.get("$unset")).isEqualTo(new Document("sourceId", 1));
    });
  }

  @Test
  void should_setLastScrapeFieldsAndUnsetMissingOnes_when_recordingScrape() {
    given(
            mongo.updateFirst(
                any(Query.class),
                any(Update.class),
                org.mockito.ArgumentMatchers.eq(ProductDocument.class)))
        .willReturn(UpdateResult.acknowledged(1, 1L, null));

    boolean found =
        repository()
            .recordScrape(
                Issuer.UNICREDIT,
                "LU3059551591",
                new ProductScrape("run", ProductScrapeStatus.SUCCESS, null, "ex1", NOW));

    ArgumentCaptor<Update> update = ArgumentCaptor.forClass(Update.class);
    then(mongo)
        .should()
        .updateFirst(
            any(Query.class),
            update.capture(),
            org.mockito.ArgumentMatchers.eq(ProductDocument.class));
    Document object = update.getValue().getUpdateObject();
    assertSoftly(softly -> {
      softly.assertThat(found).isTrue();
      softly
          .assertThat(object.get("$set"))
          .isEqualTo(
              new Document("lastScrape.status", "SUCCESS")
                  .append("lastScrape.runId", "run")
                  .append("lastScrape.scrapedAt", NOW)
                  .append("lastScrape.extractionId", "ex1"));
      softly.assertThat(object.get("$unset")).isEqualTo(new Document("lastScrape.errorMessage", 1));
      softly.assertThat(object.get("$max")).isEqualTo(new Document("updatedAt", NOW));
    });
  }

  @Test
  void should_returnFalse_when_noProductMatchesScrape() {
    given(
            mongo.updateFirst(
                any(Query.class),
                any(Update.class),
                org.mockito.ArgumentMatchers.eq(ProductDocument.class)))
        .willReturn(UpdateResult.acknowledged(0, 0L, null));

    boolean found =
        repository()
            .recordScrape(
                Issuer.UNICREDIT,
                "LU3059551591",
                new ProductScrape("run", ProductScrapeStatus.SUCCESS, null, null, NOW));

    assertSoftly(softly -> softly.assertThat(found).isFalse());
  }

  @Test
  void should_deactivateActiveProductsListedBefore_when_deactivating() {
    given(
            mongo.updateMulti(
                any(Query.class),
                any(Update.class),
                org.mockito.ArgumentMatchers.eq(ProductDocument.class)))
        .willReturn(UpdateResult.acknowledged(3, 3L, null));

    long changed = repository().deactivateListedBefore(Issuer.UNICREDIT, NOW);

    ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
    ArgumentCaptor<Update> update = ArgumentCaptor.forClass(Update.class);
    then(mongo)
        .should()
        .updateMulti(
            query.capture(),
            update.capture(),
            org.mockito.ArgumentMatchers.eq(ProductDocument.class));
    assertSoftly(softly -> {
      softly.assertThat(changed).isEqualTo(3);
      softly
          .assertThat(query.getValue().getQueryObject())
          .isEqualTo(
              new Document("issuer", "UNICREDIT")
                  .append("active", true)
                  .append("lastListedAt", new Document("$lt", NOW)));
      softly
          .assertThat(update.getValue().getUpdateObject().get("$set"))
          .isEqualTo(new Document("active", false));
    });
  }

  @Test
  void should_notQuery_when_isinListIsEmpty() {
    List<CatalogProduct> found = repository().findByIssuerAndIsins(Issuer.UNICREDIT, List.of());

    assertSoftly(softly -> softly.assertThat(found).isEmpty());
    then(mongo).shouldHaveNoInteractions();
  }

  @Test
  void should_mapDocuments_when_findingByIsins() {
    given(mongo.find(any(Query.class), org.mockito.ArgumentMatchers.eq(ProductDocument.class)))
        .willReturn(
            List.of(
                new ProductDocument(
                    "id1",
                    "UNICREDIT",
                    "LU3059551591",
                    "Fund U",
                    "https://k/u.pdf",
                    null,
                    true,
                    NOW,
                    NOW,
                    "run",
                    null,
                    NOW)));

    List<CatalogProduct> found =
        repository().findByIssuerAndIsins(Issuer.UNICREDIT, List.of("LU3059551591"));

    assertSoftly(softly -> {
      softly.assertThat(found).hasSize(1);
      softly.assertThat(found.getFirst().active()).isTrue();
      softly.assertThat(found.getFirst().product().isin()).isEqualTo("LU3059551591");
    });
  }

  @Test
  void should_countActiveProductsOfIssuer_when_countingActive() {
    given(mongo.count(any(Query.class), org.mockito.ArgumentMatchers.eq(ProductDocument.class)))
        .willReturn(7L);

    long count = repository().countActive(Issuer.UNICREDIT);

    ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
    then(mongo)
        .should()
        .count(query.capture(), org.mockito.ArgumentMatchers.eq(ProductDocument.class));
    assertSoftly(softly -> {
      softly.assertThat(count).isEqualTo(7);
      softly
          .assertThat(query.getValue().getQueryObject())
          .isEqualTo(new Document("issuer", "UNICREDIT").append("active", true));
    });
  }

  @Test
  void should_countActiveProductsListedBefore_when_countingStale() {
    given(mongo.count(any(Query.class), org.mockito.ArgumentMatchers.eq(ProductDocument.class)))
        .willReturn(2L);

    long count = repository().countActiveListedBefore(Issuer.UNICREDIT, NOW);

    ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
    then(mongo)
        .should()
        .count(query.capture(), org.mockito.ArgumentMatchers.eq(ProductDocument.class));
    assertSoftly(softly -> {
      softly.assertThat(count).isEqualTo(2);
      softly
          .assertThat(query.getValue().getQueryObject())
          .isEqualTo(
              new Document("issuer", "UNICREDIT")
                  .append("active", true)
                  .append("lastListedAt", new Document("$lt", NOW)));
    });
  }
}
