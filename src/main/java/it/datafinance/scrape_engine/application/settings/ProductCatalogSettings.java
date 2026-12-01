package it.datafinance.scrape_engine.application.settings;

/**
 * Settings of the product catalog.
 *
 * @param maxDeactivationShare a listing that would deactivate more than this share (0 to 1) of the
 *     issuer's active products is not trusted and deactivates nothing
 */
public record ProductCatalogSettings(double maxDeactivationShare) {

  public ProductCatalogSettings {
    if (maxDeactivationShare < 0 || maxDeactivationShare > 1) {
      throw new IllegalArgumentException("products.max-deactivation-share must be between 0 and 1");
    }
  }
}
