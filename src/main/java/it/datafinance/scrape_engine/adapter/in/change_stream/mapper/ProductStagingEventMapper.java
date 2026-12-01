package it.datafinance.scrape_engine.adapter.in.change_stream.mapper;

import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.Product;
import it.datafinance.scrape_engine.domain.model.ProductEvent;
import it.datafinance.scrape_engine.domain.model.ProductScrape;
import it.datafinance.scrape_engine.domain.model.ProductScrapeStatus;
import java.net.URI;
import java.time.Instant;
import java.util.Date;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Decodes a document of the staging collection into a {@link ProductEvent}. The field names repeat
 * the ones the persistence adapter writes: the contract test keeps the two in step.
 */
@Component
public class ProductStagingEventMapper {

  public ProductEvent toEvent(Document document) {
    String type = required(document, "type", String.class);
    try {
      Issuer issuer = Issuer.valueOf(required(document, "issuer", String.class));
      String runId = required(document, "runId", String.class);
      Instant occurredAt = required(document, "occurredAt", Date.class).toInstant();
      return switch (type) {
        case "LISTED" ->
            new ProductEvent.Listed(
                new Product(
                    issuer,
                    required(document, "isin", String.class),
                    required(document, "name", String.class),
                    URI.create(required(document, "kidUrl", String.class)),
                    optional(document, "sourceId")),
                runId,
                occurredAt);
        case "SCRAPED" ->
            new ProductEvent.Scraped(
                issuer,
                required(document, "isin", String.class),
                new ProductScrape(
                    runId,
                    ProductScrapeStatus.valueOf(required(document, "status", String.class)),
                    optional(document, "errorMessage"),
                    optional(document, "extractionId"),
                    occurredAt));
        case "LISTING_COMPLETED" -> new ProductEvent.ListingCompleted(issuer, runId, occurredAt);
        default -> throw new IllegalArgumentException("unknown type " + type);
      };
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException(
          "product_staging event " + document.get("_id") + ": " + e.getMessage(), e);
    }
  }

  private static <T> T required(Document document, String field, Class<T> type) {
    Object value = document.get(field);
    if (!type.isInstance(value)) {
      throw new IllegalArgumentException("missing or invalid field " + field);
    }
    return type.cast(value);
  }

  private static @Nullable String optional(Document document, String field) {
    Object value = document.get(field);
    return value instanceof String string ? string : null;
  }
}
