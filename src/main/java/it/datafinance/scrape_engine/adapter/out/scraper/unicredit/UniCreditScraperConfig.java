package it.datafinance.scrape_engine.adapter.out.scraper.unicredit;

import it.datafinance.scrape_engine.adapter.out.scraper.common.JsoupScraperHttpClient;
import it.datafinance.scrape_engine.application.port.out.KidSource;
import java.util.Map;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableConfigurationProperties(UniCreditScraperProperties.class)
class UniCreditScraperConfig {

  @Bean
  KidSource unicreditKidSource(UniCreditScraperProperties properties, JsonMapper jsonMapper) {
    Map<String, String> headers =
        Map.of(
            "Accept", "*/*", "Referer", properties.referer(), "X-Requested-With", "XMLHttpRequest");
    return new UniCreditKidSource(
        new JsoupScraperHttpClient(properties.userAgent(), properties.downloadDelay(), headers),
        new UniCreditResponseReader(jsonMapper),
        properties);
  }
}
