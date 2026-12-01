package it.datafinance.scrape_engine.domain.model;

import java.time.Instant;

/** Something that happened to a product, emitted by a sync or scrape run. */
public sealed interface ProductEvent {

  Issuer issuer();

  String runId();

  Instant occurredAt();

  /** A sync run found the product in the issuer's listing. */
  record Listed(Product product, String runId, Instant occurredAt) implements ProductEvent {

    public Listed {
      requireNonNull(product, runId, occurredAt);
    }

    @Override
    public Issuer issuer() {
      return product.issuer();
    }
  }

  /** A scrape run finished one product. */
  record Scraped(Issuer issuer, String isin, ProductScrape scrape) implements ProductEvent {

    public Scraped {
      requireNonNull(issuer, isin, scrape);
      if (!Isin.isValid(isin)) {
        throw new IllegalArgumentException("not a valid ISIN: " + isin);
      }
    }

    @Override
    public String runId() {
      return scrape.runId();
    }

    @Override
    public Instant occurredAt() {
      return scrape.scrapedAt();
    }
  }

  /**
   * A sync run listed every product of the issuer: the ones not listed since {@code occurredAt} are
   * no longer offered.
   */
  record ListingCompleted(Issuer issuer, String runId, Instant occurredAt) implements ProductEvent {

    public ListingCompleted {
      requireNonNull(issuer, runId, occurredAt);
    }
  }

  private static void requireNonNull(Object... components) {
    for (Object component : components) {
      if (component == null) {
        throw new IllegalArgumentException("event components must not be null");
      }
    }
  }
}
