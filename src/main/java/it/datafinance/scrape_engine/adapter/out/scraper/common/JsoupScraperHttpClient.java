package it.datafinance.scrape_engine.adapter.out.scraper.common;

import it.datafinance.scrape_engine.domain.model.ScrapedFile;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ContentDisposition;

/**
 * One jsoup session per site: it keeps the cookies, which some pages need (they redirect to
 * themselves until the cookie they set comes back), and spaces the requests.
 */
public class JsoupScraperHttpClient implements ScraperHttpClient {

  private static final Logger log = LoggerFactory.getLogger(JsoupScraperHttpClient.class);

  private static final Duration TIMEOUT = Duration.ofSeconds(60);
  private static final String PDF_CONTENT_TYPE = "application/pdf";
  private static final int FORBIDDEN = 403;

  private final Connection session;
  private final RequestPacer pacer;

  public JsoupScraperHttpClient(
      String userAgent, Duration minInterval, Map<String, String> headers) {
    this(userAgent, headers, new RequestPacer(minInterval));
  }

  JsoupScraperHttpClient(String userAgent, Map<String, String> headers, RequestPacer pacer) {
    this.pacer = pacer;
    this.session =
        Jsoup.newSession()
            .userAgent(userAgent)
            .timeout((int) TIMEOUT.toMillis())
            // Some pages embed the whole catalogue (>2 MB), above jsoup's default body limit.
            .maxBodySize(0)
            .ignoreContentType(true)
            .ignoreHttpErrors(true)
            .headers(headers);
  }

  @Override
  public String fetchText(URI uri) throws IOException, InterruptedException {
    return get(uri).body();
  }

  @Override
  public ScrapedFile downloadPdf(URI uri) throws IOException, InterruptedException {
    Connection.Response response = get(uri);
    String contentType = response.contentType();
    if (contentType == null || !contentType.startsWith(PDF_CONTENT_TYPE)) {
      throw new IOException("Expected a PDF from " + uri + " but got " + contentType);
    }
    return new ScrapedFile(fileName(response, uri), response.bodyAsBytes());
  }

  private static String fileName(Connection.Response response, URI uri) throws IOException {
    String disposition = response.header("Content-Disposition");
    String fromHeader = null;
    if (disposition != null) {
      try {
        fromHeader = ContentDisposition.parse(disposition).getFilename();
      } catch (IllegalArgumentException e) {
        log.debug("Malformed Content-Disposition from {}: {}", uri, disposition);
      }
    }
    if (fromHeader != null && !fromHeader.isBlank()) {
      return fromHeader;
    }
    String path = uri.getPath();
    String fromPath = path == null ? "" : path.substring(path.lastIndexOf('/') + 1);
    if (fromPath.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
      return fromPath;
    }
    throw new IOException("No file name in the response from " + uri);
  }

  private Connection.Response get(URI uri) throws IOException, InterruptedException {
    pacer.awaitTurn();
    try {
      return execute(uri);
    } finally {
      pacer.release();
    }
  }

  private Connection.Response execute(URI uri) throws IOException {
    long startedAt = System.nanoTime();
    Connection.Response response;
    try {
      response = session.newRequest(uri.toURL()).execute();
    } catch (IOException e) {
      log.debug("GET {} failed: {}", uri, e.toString());
      throw e;
    }
    int status = response.statusCode();
    log.debug(
        "GET {} -> HTTP {} ({}, {} ms)",
        uri,
        status,
        response.contentType(),
        Duration.ofNanos(System.nanoTime() - startedAt).toMillis());
    if (status == FORBIDDEN) {
      throw new HttpForbiddenException(uri);
    }
    if (status < 200 || status >= 300) {
      throw new HttpStatusException(status, uri);
    }
    return response;
  }
}
