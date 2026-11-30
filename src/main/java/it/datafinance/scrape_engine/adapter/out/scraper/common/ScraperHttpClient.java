package it.datafinance.scrape_engine.adapter.out.scraper.common;

import it.datafinance.scrape_engine.domain.model.ScrapedFile;
import java.io.IOException;
import java.net.URI;

/** The HTTP calls a scraper makes to one site, which keeps its cookies between requests. */
public interface ScraperHttpClient {

  /**
   * Returns the body of a page or JSON endpoint.
   *
   * @throws HttpForbiddenException when the site answers HTTP 403
   * @throws HttpStatusException on any other status outside 2xx
   */
  String fetchText(URI uri) throws IOException, InterruptedException;

  /**
   * Downloads a PDF, named as the site names it in the Content-Disposition header or, failing that,
   * after the last segment of the URL path.
   *
   * @throws HttpForbiddenException when the site answers HTTP 403
   * @throws HttpStatusException on any other status outside 2xx
   * @throws IOException when the response is not a PDF or has no usable file name
   */
  ScrapedFile downloadPdf(URI uri) throws IOException, InterruptedException;
}
