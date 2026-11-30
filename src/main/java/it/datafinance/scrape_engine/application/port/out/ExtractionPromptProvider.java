package it.datafinance.scrape_engine.application.port.out;

import it.datafinance.scrape_engine.domain.model.ExtractionPrompt;
import it.datafinance.scrape_engine.domain.model.Issuer;

public interface ExtractionPromptProvider {

  /**
   * Returns the prompt to use now for the KIDs of the issuer. It never fails because the prompt
   * store is empty or unreadable: a bundled default is returned instead.
   */
  ExtractionPrompt activePrompt(Issuer issuer);
}
