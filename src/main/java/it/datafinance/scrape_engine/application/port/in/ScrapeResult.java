package it.datafinance.scrape_engine.application.port.in;

import java.util.List;

public sealed interface ScrapeResult {

  record Success(List<ScrapedProductSummary> products) implements ScrapeResult {}

  record Failed(String message, String code) implements ScrapeResult {}
}
