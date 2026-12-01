package it.datafinance.scrape_engine.application.port.in;

import it.datafinance.scrape_engine.domain.model.CatalogProduct;
import it.datafinance.scrape_engine.domain.model.Issuer;
import java.util.Optional;

public interface FindProductUseCase {

  Optional<CatalogProduct> find(Issuer issuer, String isin);
}
