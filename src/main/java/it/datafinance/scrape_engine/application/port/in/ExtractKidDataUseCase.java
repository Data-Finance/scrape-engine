package it.datafinance.scrape_engine.application.port.in;

import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.KidExtraction;

public interface ExtractKidDataUseCase {

  /**
   * Extracts the data of a scraped KID and stores the outcome. Always returns the saved record,
   * which may be {@code FAILED} or {@code REFUSED}: only persistence failures propagate.
   */
  KidExtraction extract(
      Issuer issuer, String productName, String isin, String fileName, byte[] pdf);
}
