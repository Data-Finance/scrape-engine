package it.datafinance.scrape_engine.domain.model;

/** A fund of an issuer with its downloaded KID. */
public record ScrapedProduct(Issuer issuer, String productName, String isin, ScrapedFile file) {}
