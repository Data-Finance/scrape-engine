package it.datafinance.scrape_engine.application.port.in;

/** An ISIN of a scrape request that will not be scraped. */
public record RejectedProduct(String isin, RejectionReason reason) {}
