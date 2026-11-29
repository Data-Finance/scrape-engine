package it.datafinance.scrape_engine.adapter.out.openai.config;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(OpenAiProperties.class)
class OpenAiConfig {

  /**
   * Name of the rate limiter, configured under {@code resilience4j.ratelimiter.instances.openai}.
   */
  static final String RATE_LIMITER_NAME = "openai";

  @Bean
  RateLimiter openAiRateLimiter(RateLimiterRegistry registry) {
    return registry.rateLimiter(RATE_LIMITER_NAME);
  }
}
