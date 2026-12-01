package it.datafinance.scrape_engine.config;

import it.datafinance.scrape_engine.application.settings.ProductCatalogSettings;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ProductCatalogConfig.ProductCatalogProperties.class)
class ProductCatalogConfig {

  /**
   * @param maxDeactivationShare see {@link ProductCatalogSettings}
   */
  @ConfigurationProperties(prefix = "products")
  record ProductCatalogProperties(@DefaultValue("0.5") double maxDeactivationShare) {}

  @Bean
  ProductCatalogSettings productCatalogSettings(ProductCatalogProperties properties) {
    return new ProductCatalogSettings(properties.maxDeactivationShare());
  }
}
