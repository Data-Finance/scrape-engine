package it.datafinance.scrape_engine.application.port.out;

import it.datafinance.scrape_engine.domain.model.ExtractionPrompt;
import it.datafinance.scrape_engine.domain.model.Issuer;

public interface ExtractionPromptProvider {

  /**
   * Returns the prompt to use now for the KIDs of the issuer.
   *
   * @throws it.datafinance.scrape_engine.application.exception.ExtractionPromptUnavailableException
   *     if the issuer has no active prompt, the active one is invalid or the store cannot be read
   */
  ExtractionPrompt activePrompt(Issuer issuer);
}
