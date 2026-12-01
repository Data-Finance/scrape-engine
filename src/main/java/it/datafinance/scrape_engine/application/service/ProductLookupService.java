package it.datafinance.scrape_engine.application.service;

import it.datafinance.scrape_engine.application.ApplicationService;
import it.datafinance.scrape_engine.application.port.in.FindProductUseCase;
import it.datafinance.scrape_engine.application.port.out.ProductRepository;
import it.datafinance.scrape_engine.domain.model.CatalogProduct;
import it.datafinance.scrape_engine.domain.model.Isin;
import it.datafinance.scrape_engine.domain.model.Issuer;
import java.util.Optional;

@ApplicationService
class ProductLookupService implements FindProductUseCase {

  private final ProductRepository products;

  ProductLookupService(ProductRepository products) {
    this.products = products;
  }

  @Override
  public Optional<CatalogProduct> find(Issuer issuer, String isin) {
    return products.find(issuer, Isin.normalize(isin));
  }
}
