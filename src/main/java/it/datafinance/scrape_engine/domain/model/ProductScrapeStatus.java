package it.datafinance.scrape_engine.domain.model;

/** How the latest scrape of a product ended. Stored by name. */
public enum ProductScrapeStatus {
  SUCCESS,
  REFUSED,
  EXTRACTION_FAILED,
  DOWNLOAD_FAILED,
  ACCESS_DENIED
}
