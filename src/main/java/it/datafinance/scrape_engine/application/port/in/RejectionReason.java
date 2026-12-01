package it.datafinance.scrape_engine.application.port.in;

public enum RejectionReason {
  INVALID_ISIN,
  DUPLICATE,
  UNKNOWN_PRODUCT,
  INACTIVE_PRODUCT
}
