package it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ExtractionPromptProperties.class)
class ExtractionPromptConfig {}
