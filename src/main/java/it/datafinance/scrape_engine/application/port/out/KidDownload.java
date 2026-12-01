package it.datafinance.scrape_engine.application.port.out;

import it.datafinance.scrape_engine.domain.model.ScrapedFile;

/** The outcome of downloading one KID. */
public sealed interface KidDownload {

  record Downloaded(ScrapedFile file) implements KidDownload {}

  /** The KID could not be obtained, for the given reason. */
  record Failed(String reason) implements KidDownload {}
}
