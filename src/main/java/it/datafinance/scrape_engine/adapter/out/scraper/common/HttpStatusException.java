package it.datafinance.scrape_engine.adapter.out.scraper.common;

import java.io.IOException;
import java.net.URI;

/** The site answered with a status outside 2xx. */
public class HttpStatusException extends IOException {

  private final int status;

  public HttpStatusException(int status, URI uri) {
    this("HTTP " + status + " from " + uri, status);
  }

  HttpStatusException(String message, int status) {
    super(message);
    this.status = status;
  }

  public int status() {
    return status;
  }
}
