package it.datafinance.scrape_engine.adapter.out.scraper.common;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import it.datafinance.scrape_engine.domain.model.ScrapedFile;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class JsoupScraperHttpClientTest {

  private static final byte[] PDF = "%PDF-1.5 content".getBytes(StandardCharsets.UTF_8);

  private final JsoupScraperHttpClient client =
      new JsoupScraperHttpClient("test-agent", Duration.ZERO, Map.of("X-Test", "configured"));
  private HttpServer server;

  @BeforeEach
  void startServer() throws IOException {
    server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    // Like the real page: redirects to itself until the cookie it sets comes back
    server.createContext(
        "/page",
        exchange -> {
          String cookie = exchange.getRequestHeaders().getFirst("Cookie");
          if (cookie == null || !cookie.contains("lang=it-IT")) {
            exchange.getResponseHeaders().add("Set-Cookie", "lang=it-IT; path=/");
            exchange.getResponseHeaders().add("Location", "/page");
            respond(exchange, 302, "text/html", new byte[0]);
          } else {
            String agent = exchange.getRequestHeaders().getFirst("User-Agent");
            respond(
                exchange,
                200,
                "text/html; charset=utf-8",
                ("<html>" + agent + "</html>").getBytes(StandardCharsets.UTF_8));
          }
        });
    server.createContext(
        "/kid",
        exchange -> {
          exchange
              .getResponseHeaders()
              .add("Content-Disposition", "attachment; filename=55_11788-1_IT0005506610.pdf");
          respond(exchange, 200, "application/pdf", PDF);
        });
    server.createContext("/unnamed", exchange -> respond(exchange, 200, "application/pdf", PDF));
    server.createContext("/docs/", exchange -> respond(exchange, 200, "application/pdf", PDF));
    server.createContext(
        "/headers",
        exchange ->
            respond(
                exchange,
                200,
                "text/plain",
                exchange.getRequestHeaders().getFirst("X-Test").getBytes(StandardCharsets.UTF_8)));
    server.createContext(
        "/not-a-pdf",
        exchange -> {
          exchange.getResponseHeaders().add("Content-Disposition", "attachment; filename=a.pdf");
          respond(exchange, 200, "text/html", "<html></html>".getBytes(StandardCharsets.UTF_8));
        });
    server.createContext(
        "/denied",
        exchange ->
            respond(exchange, 403, "text/html", "Access Denied".getBytes(StandardCharsets.UTF_8)));
    server.createContext(
        "/docs-malformed/",
        exchange -> {
          exchange
              .getResponseHeaders()
              .add("Content-Disposition", "attachment; filename*=NOT-A-CHARSET''a.pdf");
          respond(exchange, 200, "application/pdf", PDF);
        });
    server.createContext(
        "/missing",
        exchange -> respond(exchange, 404, "text/html", "gone".getBytes(StandardCharsets.UTF_8)));
    server.createContext(
        "/broken",
        exchange -> respond(exchange, 500, "text/html", "error".getBytes(StandardCharsets.UTF_8)));
    server.start();
  }

  @AfterEach
  void stopServer() {
    server.stop(0);
  }

  @Test
  void should_returnPageHtml_when_pageRedirectsToItselfToSetCookies() throws Exception {
    String html = client.fetchText(url("/page"));

    assertSoftly(softly -> softly.assertThat(html).isEqualTo("<html>test-agent</html>"));
  }

  @Test
  void should_returnFileNamedAfterContentDisposition_when_downloadingPdf() throws Exception {
    ScrapedFile file = client.downloadPdf(url("/kid"));

    assertSoftly(softly -> {
      softly.assertThat(file.fileName()).isEqualTo("55_11788-1_IT0005506610.pdf");
      softly.assertThat(file.data()).isEqualTo(PDF);
    });
  }

  @Test
  void should_nameFileAfterUrlPath_when_noContentDispositionAndPathEndsWithPdf() throws Exception {
    ScrapedFile file = client.downloadPdf(url("/docs/EU_PRIIP_KID_LU3059551591.pdf"));

    assertSoftly(softly -> {
      softly.assertThat(file.fileName()).isEqualTo("EU_PRIIP_KID_LU3059551591.pdf");
      softly.assertThat(file.data()).isEqualTo(PDF);
    });
  }

  @Test
  void should_nameFileAfterUrlPath_when_contentDispositionIsMalformed() throws Exception {
    ScrapedFile file = client.downloadPdf(url("/docs-malformed/KID_LU3059551591.pdf"));

    assertSoftly(softly -> softly.assertThat(file.fileName()).isEqualTo("KID_LU3059551591.pdf"));
  }

  @Test
  void should_sendConfiguredHeaders_when_requesting() throws Exception {
    String html = client.fetchText(url("/headers"));

    assertSoftly(softly -> softly.assertThat(html).isEqualTo("configured"));
  }

  @Test
  void should_throwHttpStatusWith404_when_fileIsMissing() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> client.downloadPdf(url("/missing")))
            .isExactlyInstanceOf(HttpStatusException.class)
            .satisfies(e -> softly.assertThat(((HttpStatusException) e).status()).isEqualTo(404)));
  }

  @Test
  void should_throwAccessDenied_when_serverAnswers403() {
    assertSoftly(softly -> {
      softly
          .assertThatThrownBy(() -> client.downloadPdf(url("/denied")))
          .isInstanceOf(HttpForbiddenException.class);
      softly
          .assertThatThrownBy(() -> client.fetchText(url("/denied")))
          .isInstanceOf(HttpForbiddenException.class);
    });
  }

  @Test
  void should_throwIOException_when_responseIsNotAUsablePdf() {
    assertSoftly(softly -> {
      softly
          .assertThatThrownBy(() -> client.downloadPdf(url("/broken")))
          .isExactlyInstanceOf(HttpStatusException.class)
          .hasMessageContaining("HTTP 500");
      softly
          .assertThatThrownBy(() -> client.downloadPdf(url("/not-a-pdf")))
          .isExactlyInstanceOf(IOException.class)
          .hasMessageContaining("Expected a PDF");
      softly
          .assertThatThrownBy(() -> client.downloadPdf(url("/unnamed")))
          .isExactlyInstanceOf(IOException.class)
          .hasMessageContaining("No file name");
    });
  }

  private URI url(String path) {
    return URI.create("http://localhost:" + server.getAddress().getPort() + path);
  }

  private static void respond(HttpExchange exchange, int status, String contentType, byte[] body)
      throws IOException {
    exchange.getResponseHeaders().add("Content-Type", contentType);
    exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
    if (body.length > 0) {
      exchange.getResponseBody().write(body);
    }
    exchange.close();
  }
}
