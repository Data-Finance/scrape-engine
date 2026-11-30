package it.datafinance.scrape_engine.adapter.out.scraper.common;

import java.net.URI;

/**
 * The site refused the request (HTTP 403), typically because of bot protection or rate limiting.
 */
public class HttpForbiddenException extends HttpStatusException {

  public HttpForbiddenException(URI uri) {
    super("Access denied for " + uri, 403);
  }
}
