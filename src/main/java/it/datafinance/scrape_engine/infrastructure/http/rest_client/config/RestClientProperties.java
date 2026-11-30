package it.datafinance.scrape_engine.infrastructure.http.rest_client.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "http.rest-client")
record RestClientProperties(
    @DefaultValue("300s") Duration connectTimeout, @DefaultValue("300") Duration readTimeout) {}
