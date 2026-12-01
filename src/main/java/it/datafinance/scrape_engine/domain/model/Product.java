package it.datafinance.scrape_engine.domain.model;

import java.net.URI;
import org.jspecify.annotations.Nullable;

/**
 * A fund listed by an issuer, identified by issuer and ISIN.
 *
 * @param kidUrl where its KID is downloaded from
 * @param sourceId the issuer's own identifier of the product, when it has one
 */
public record Product(
    Issuer issuer, String isin, String name, URI kidUrl, @Nullable String sourceId) {

  public Product {
    if (issuer == null || isin == null || name == null || kidUrl == null) {
      throw new IllegalArgumentException("issuer, isin, name and kidUrl must not be null");
    }
    if (!Isin.isValid(isin)) {
      throw new IllegalArgumentException("not a valid ISIN: " + isin);
    }
    if (name.isBlank()) {
      throw new IllegalArgumentException("name must not be blank");
    }
  }
}
