package it.datafinance.scrape_engine.adapter.in.change_stream.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ProductStagingWatcherProperties.class)
class ProductStagingWatcherConfig {}
