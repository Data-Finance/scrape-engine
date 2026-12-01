package it.datafinance.scrape_engine.application.port.in;

import it.datafinance.scrape_engine.domain.model.ProductEvent;

public interface ApplyProductEventUseCase {

  /** Updates the catalog with the event. Idempotent: applying it again changes nothing. */
  void apply(ProductEvent event);
}
