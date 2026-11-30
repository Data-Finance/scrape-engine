package it.datafinance.scrape_engine.application.port.in;

import it.datafinance.scrape_engine.domain.model.Issuer;
import java.net.URI;
import org.jspecify.annotations.Nullable;

public interface ScrapeKidsUseCase {

  /**
   * Lists the KIDs of an issuer, downloads each one and hands it to the data extraction. A KID that
   * fails never stops the run.
   *
   * @param siteUrl overrides the configured page or list URL of the issuer, null to use the
   *     configured one
   */
  ScrapeResult scrape(Issuer issuer, @Nullable URI siteUrl);
}
