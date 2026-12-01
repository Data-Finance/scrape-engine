package it.datafinance.scrape_engine.adapter.out.scrape_queue.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ScrapeQueueProperties.class)
class ScrapeQueueConfig {}
