package it.datafinance.scrape_engine.adapter.out.persistence.product;

import static it.datafinance.scrape_engine.adapter.out.persistence.product.document.ProductDocument.*;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import it.datafinance.scrape_engine.adapter.out.persistence.product.document.LastScrapeDocument;
import it.datafinance.scrape_engine.adapter.out.persistence.product.document.ProductDocument;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions;
import org.springframework.data.mongodb.core.convert.NoOpDbRefResolver;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;

/**
 * {@code MongoProductRepository} updates fields by the names in {@link ProductDocument}. This
 * proves those names are the ones Spring Data writes and reads for the record.
 */
class ProductDocumentContractTest {

  private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");

  private static MappingMongoConverter converter() {
    MongoCustomConversions conversions = new MongoCustomConversions(List.of());
    MongoMappingContext context = new MongoMappingContext();
    context.setSimpleTypeHolder(conversions.getSimpleTypeHolder());
    MappingMongoConverter converter =
        new MappingMongoConverter(NoOpDbRefResolver.INSTANCE, context);
    converter.setCustomConversions(conversions);
    converter.afterPropertiesSet();
    return converter;
  }

  private static Object path(Document document, String path) {
    Object current = document;
    for (String key : path.split("\\.")) {
      current = current instanceof Document nested ? nested.get(key) : null;
    }
    return current;
  }

  @Test
  void should_writeFieldsUnderTheConstantNames_when_documentIsWritten() {
    ProductDocument product =
        new ProductDocument(
            null,
            "UNICREDIT",
            "LU3059551591",
            "Fund",
            "https://k/a.pdf",
            "42",
            true,
            NOW,
            NOW,
            "run0",
            new LastScrapeDocument("SUCCESS", "msg", "ex1", "run1", NOW),
            NOW);
    Document written = new Document();
    converter().write(product, written);

    List<String> paths =
        List.of(
            ISSUER,
            ISIN,
            NAME,
            KID_URL,
            SOURCE_ID,
            ACTIVE,
            FIRST_SEEN_AT,
            LAST_LISTED_AT,
            LAST_LISTED_RUN_ID,
            UPDATED_AT,
            LAST_SCRAPE_STATUS,
            LAST_SCRAPE_ERROR_MESSAGE,
            LAST_SCRAPE_EXTRACTION_ID,
            LAST_SCRAPE_RUN_ID,
            LAST_SCRAPE_SCRAPED_AT);
    Set<String> topLevel = new HashSet<>(written.keySet());
    topLevel.removeAll(Set.of("_id", "_class", "lastScrape"));
    Set<String> expectedTopLevel = new HashSet<>();
    paths.stream().filter(p -> !p.contains(".")).forEach(expectedTopLevel::add);
    Document lastScrape = (Document) written.get("lastScrape");
    assertSoftly(softly -> {
      paths.forEach(p -> softly.assertThat(path(written, p)).as(p).isNotNull());
      softly.assertThat(topLevel).isEqualTo(expectedTopLevel);
      softly
          .assertThat(lastScrape.keySet())
          .containsExactlyInAnyOrder(
              "status", "errorMessage", "extractionId", "runId", "scrapedAt");
    });
  }

  @Test
  void should_readDocumentBuiltFromTheConstantNames_when_documentIsRead() {
    Document stored =
        new Document(ISSUER, "UNICREDIT")
            .append(ISIN, "LU3059551591")
            .append(NAME, "Fund")
            .append(KID_URL, "https://k/a.pdf")
            .append(ACTIVE, true)
            .append(FIRST_SEEN_AT, java.util.Date.from(NOW))
            .append(LAST_LISTED_AT, java.util.Date.from(NOW))
            .append(LAST_LISTED_RUN_ID, "run0")
            .append(UPDATED_AT, java.util.Date.from(NOW))
            .append(
                "lastScrape",
                new Document("status", "REFUSED")
                    .append("runId", "run1")
                    .append("scrapedAt", java.util.Date.from(NOW)));

    ProductDocument read = converter().read(ProductDocument.class, stored);

    assertSoftly(softly -> {
      softly.assertThat(read.isin()).isEqualTo("LU3059551591");
      softly.assertThat(read.active()).isTrue();
      softly.assertThat(read.lastListedRunId()).isEqualTo("run0");
      softly.assertThat(read.lastScrape().status()).isEqualTo("REFUSED");
      softly.assertThat(read.lastScrape().scrapedAt()).isEqualTo(NOW);
    });
  }
}
