package it.datafinance.scrape_engine.adapter.out.scraper.eurizon;

import it.datafinance.scrape_engine.adapter.out.scraper.common.JsoupScraperHttpClient;
import it.datafinance.scrape_engine.application.port.out.KidSource;
import java.util.Map;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableConfigurationProperties(EurizonScraperProperties.class)
class EurizonScraperConfig {

  @Bean
  KidSource eurizonKidSource(EurizonScraperProperties properties, JsonMapper jsonMapper) {
    return new EurizonKidSource(
        new JsoupScraperHttpClient(properties.userAgent(), properties.downloadDelay(), Map.of()),
        new EurizonPageExtractor(jsonMapper),
        properties);
  }
}
