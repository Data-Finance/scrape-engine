package it.datafinance.scrape_engine.adapter.out.scraper.unicredit;

import it.datafinance.scrape_engine.adapter.out.scraper.common.JsoupScraperHttpClient;
import it.datafinance.scrape_engine.adapter.out.scraper.common.ScraperHttpClient;
import it.datafinance.scrape_engine.application.port.out.KidDownloader;
import it.datafinance.scrape_engine.application.port.out.ProductListProvider;
import java.util.Map;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableConfigurationProperties(UniCreditScraperProperties.class)
class UniCreditScraperConfig {

  /** One client for the list and the downloads, so they share cookies and request pacing. */
  private final ScraperHttpClient client;

  UniCreditScraperConfig(UniCreditScraperProperties properties) {
    Map<String, String> headers =
        Map.of(
            "Accept", "*/*", "Referer", properties.referer(), "X-Requested-With", "XMLHttpRequest");
    this.client =
        new JsoupScraperHttpClient(properties.userAgent(), properties.downloadDelay(), headers);
  }

  @Bean
  UniCreditResponseReader unicreditResponseReader(JsonMapper jsonMapper) {
    return new UniCreditResponseReader(jsonMapper);
  }

  @Bean
  ProductListProvider unicreditProductListProvider(
      UniCreditScraperProperties properties, UniCreditResponseReader reader) {
    return new UniCreditProductListProvider(client, reader, properties);
  }

  @Bean
  KidDownloader unicreditKidDownloader(
      UniCreditScraperProperties properties, UniCreditResponseReader reader) {
    return new UniCreditKidDownloader(client, reader, properties);
  }
}
