package it.datafinance.scrape_engine.application.port.out;

import java.net.URI;
import org.jspecify.annotations.Nullable;

/**
 * A KID listed by an issuer's site, not downloaded yet.
 *
 * @param isin null when the issuer only gives it in the downloaded file
 * @param sourceId the issuer's own identifier of the product, when it has one
 */
public record KidReference(
    String productName, @Nullable String isin, URI url, @Nullable String sourceId) {}
