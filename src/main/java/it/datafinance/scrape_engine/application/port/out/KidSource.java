package it.datafinance.scrape_engine.application.port.out;

import it.datafinance.scrape_engine.application.exception.KidSourceAccessDeniedException;
import it.datafinance.scrape_engine.application.exception.KidSourceUnavailableException;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.ScrapedProduct;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Where the KIDs of one issuer are listed and downloaded from. */
public interface KidSource {

  Issuer issuer();

  /** Maximum number of KIDs per run, 0 for all of them. */
  int maxKids();

  /**
   * Lists the distinct KIDs in the order of the site.
   *
   * @param siteUrl overrides the configured list or page URL, null to use the configured one
   * @throws KidSourceUnavailableException when the list cannot be fetched
   * @throws KidSourceAccessDeniedException when the site refuses the request
   */
  List<KidReference> listKids(@Nullable URI siteUrl) throws InterruptedException;

  /**
   * Downloads a KID. An empty result means it was skipped, and the source logs why.
   *
   * @throws KidSourceAccessDeniedException when the site refuses the request: the run must stop
   */
  Optional<ScrapedProduct> download(KidReference kid) throws InterruptedException;
}
