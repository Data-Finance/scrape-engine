package it.datafinance.scrape_engine.application.port.out;

import it.datafinance.scrape_engine.application.exception.KidExtractionException;

public interface KidDataExtractor {

  /**
   * @throws KidExtractionException on any failure to obtain the data
   */
  KidExtractionResult extract(String fileName, byte[] pdf);
}
