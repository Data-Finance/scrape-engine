package it.datafinance.scrape_engine.application.port.out;

import it.datafinance.scrape_engine.domain.model.ProductEvent;
import java.util.List;

/** Where sync and scrape runs write their events, to be applied to the catalog. */
public interface ProductStaging {

  /** Appends the events in order: a later event is never stored without the earlier ones. */
  void append(List<ProductEvent> events);
}
