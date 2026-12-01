package it.datafinance.scrape_engine.adapter.in.web.exception;

/** No product with the ISIN in the request path. */
public class ProductNotFoundException extends RuntimeException {

  public ProductNotFoundException(String isin) {
    super("No product " + isin);
  }
}
