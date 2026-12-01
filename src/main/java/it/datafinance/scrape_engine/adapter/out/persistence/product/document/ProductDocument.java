package it.datafinance.scrape_engine.adapter.out.persistence.product.document;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Mongo representation of a product, unique per issuer and ISIN. The issuer is stored as its name.
 *
 * @param active whether the issuer still lists it
 * @param lastScrape the outcome of the latest scrape, absent until the product is scraped
 * @param updatedAt time of the latest event applied
 */
@Document(ProductDocument.COLLECTION)
public record ProductDocument(
    @Id @Nullable String id,
    String issuer,
    String isin,
    String name,
    String kidUrl,
    @Nullable String sourceId,
    boolean active,
    Instant firstSeenAt,
    Instant lastListedAt,
    String lastListedRunId,
    @Nullable LastScrapeDocument lastScrape,
    Instant updatedAt) {

  public static final String COLLECTION = "products";
  public static final String ISSUER = "issuer";
  public static final String ISIN = "isin";
  public static final String NAME = "name";
  public static final String KID_URL = "kidUrl";
  public static final String SOURCE_ID = "sourceId";
  public static final String ACTIVE = "active";
  public static final String FIRST_SEEN_AT = "firstSeenAt";
  public static final String LAST_LISTED_AT = "lastListedAt";
  public static final String LAST_LISTED_RUN_ID = "lastListedRunId";
  public static final String UPDATED_AT = "updatedAt";
  public static final String LAST_SCRAPE_STATUS = "lastScrape.status";
  public static final String LAST_SCRAPE_ERROR_MESSAGE = "lastScrape.errorMessage";
  public static final String LAST_SCRAPE_EXTRACTION_ID = "lastScrape.extractionId";
  public static final String LAST_SCRAPE_RUN_ID = "lastScrape.runId";
  public static final String LAST_SCRAPE_SCRAPED_AT = "lastScrape.scrapedAt";
}
