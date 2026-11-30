package it.datafinance.scrape_engine.application.port.in;

/** A downloaded KID without its content, which is not kept in memory during a scrape. */
public record ScrapedProductSummary(
    String productName, String isin, String fileName, int sizeBytes) {}
