package it.datafinance.scrape_engine.application.port.out;

import it.datafinance.scrape_engine.application.exception.KidExtractionException;
import it.datafinance.scrape_engine.domain.model.ExtractionPrompt;

public interface KidDataExtractor {

  /**
   * Sends the PDF to the model with the given prompt.
   *
   * @throws KidExtractionException on any failure to obtain the data
   */
  KidExtractionResult extract(ExtractionPrompt prompt, String fileName, byte[] pdf);
}
