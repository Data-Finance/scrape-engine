package it.datafinance.scrape_engine.adapter.in.change_stream;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import it.datafinance.scrape_engine.adapter.in.change_stream.mapper.ProductStagingEventMapper;
import it.datafinance.scrape_engine.adapter.out.persistence.product_staging.mapper.ProductStagingDocumentMapper;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.Product;
import it.datafinance.scrape_engine.domain.model.ProductEvent;
import it.datafinance.scrape_engine.domain.model.ProductScrape;
import it.datafinance.scrape_engine.domain.model.ProductScrapeStatus;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions;
import org.springframework.data.mongodb.core.convert.NoOpDbRefResolver;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;

/**
 * The persistence adapter writes the staging documents and the change stream adapter reads them,
 * each with its own field names. This keeps the two in step.
 */
class ProductStagingContractTest {

  private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");

  @Test
  void should_decodeWhatPersistenceWrites_when_roundTrippingEveryEventType() {
    MongoCustomConversions conversions = new MongoCustomConversions(List.of());
    MongoMappingContext context = new MongoMappingContext();
    context.setSimpleTypeHolder(conversions.getSimpleTypeHolder());
    MappingMongoConverter converter =
        new MappingMongoConverter(NoOpDbRefResolver.INSTANCE, context);
    converter.setCustomConversions(conversions);
    converter.afterPropertiesSet();
    ProductStagingDocumentMapper writer = new ProductStagingDocumentMapper();
    ProductStagingEventMapper reader = new ProductStagingEventMapper();
    List<ProductEvent> events =
        List.of(
            new ProductEvent.Listed(
                new Product(
                    Issuer.UNICREDIT, "LU3059551591", "Fund", URI.create("https://k/a.pdf"), "42"),
                "run",
                NOW),
            new ProductEvent.Listed(
                new Product(
                    Issuer.UNICREDIT, "LU1111111118", "Other", URI.create("https://k/b.pdf"), null),
                "run",
                NOW),
            new ProductEvent.Scraped(
                Issuer.UNICREDIT,
                "LU3059551591",
                new ProductScrape("run", ProductScrapeStatus.SUCCESS, null, "ex1", NOW)),
            new ProductEvent.Scraped(
                Issuer.UNICREDIT,
                "LU3059551591",
                new ProductScrape("run", ProductScrapeStatus.DOWNLOAD_FAILED, "gone", null, NOW)),
            new ProductEvent.ListingCompleted(Issuer.UNICREDIT, "run", NOW));

    List<ProductEvent> decoded =
        events.stream()
            .map(event -> {
              Document written = new Document();
              converter.write(writer.toDocument(event), written);
              return reader.toEvent(written);
            })
            .toList();

    assertSoftly(softly -> softly.assertThat(decoded).isEqualTo(events));
  }
}
