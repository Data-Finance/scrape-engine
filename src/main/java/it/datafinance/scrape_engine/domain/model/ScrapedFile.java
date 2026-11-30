package it.datafinance.scrape_engine.domain.model;

/** A downloaded document with the name the issuer's site gave it. */
public record ScrapedFile(String fileName, byte[] data) {}
