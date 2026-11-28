package it.datafinance.scrape_engine.infrastructure.http.rest_client;

import it.datafinance.scrape_engine.infrastructure.http.RestApiClient;
import it.datafinance.scrape_engine.infrastructure.http.RestApiException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
class SpringRestApiClient implements RestApiClient {

  private static final Logger log = LoggerFactory.getLogger(SpringRestApiClient.class);

  private final RestClient restClient;

  SpringRestApiClient(RestClient restClient) {
    this.restClient = restClient;
  }

  @Override
  public <T> T get(URI uri, Map<String, String> headers, Class<T> responseType) {
    return requireBody(
        HttpMethod.GET, uri, call(HttpMethod.GET, uri, headers, null, s -> s.body(responseType)));
  }

  @Override
  public <T> T get(
      URI uri, Map<String, String> headers, ParameterizedTypeReference<T> responseType) {
    return requireBody(
        HttpMethod.GET, uri, call(HttpMethod.GET, uri, headers, null, s -> s.body(responseType)));
  }

  @Override
  public <T> T post(URI uri, Map<String, String> headers, Object body, Class<T> responseType) {
    return requireBody(
        HttpMethod.POST, uri, call(HttpMethod.POST, uri, headers, body, s -> s.body(responseType)));
  }

  @Override
  public <T> T put(URI uri, Map<String, String> headers, Object body, Class<T> responseType) {
    return requireBody(
        HttpMethod.PUT, uri, call(HttpMethod.PUT, uri, headers, body, s -> s.body(responseType)));
  }

  @Override
  public void delete(URI uri, Map<String, String> headers) {
    call(HttpMethod.DELETE, uri, headers, null, s -> s.toBodilessEntity());
  }

  @Override
  public void upload(URI uri, Map<String, String> headers, byte[] body, MediaType contentType) {
    call(HttpMethod.POST, uri, headers, body, contentType, s -> s.toBodilessEntity());
  }

  private <T> @Nullable T call(
      HttpMethod method,
      URI uri,
      Map<String, String> headers,
      @Nullable Object body,
      Function<RestClient.ResponseSpec, @Nullable T> extractor) {
    return call(method, uri, headers, body, MediaType.APPLICATION_JSON, extractor);
  }

  private <T> @Nullable T call(
      HttpMethod method,
      URI uri,
      Map<String, String> headers,
      @Nullable Object body,
      MediaType contentType,
      Function<RestClient.ResponseSpec, @Nullable T> extractor) {
    long startedAt = System.nanoTime();
    RestClient.RequestBodySpec request =
        restClient
            .method(method)
            .uri(uri)
            .accept(MediaType.APPLICATION_JSON)
            .headers(h -> headers.forEach(h::set));
    if (body != null) {
      request.contentType(contentType).body(body);
    }
    try {
      T result =
          extractor.apply(
              request
                  .retrieve()
                  .onStatus(
                      HttpStatusCode::isError,
                      (req, res) -> {
                        int status = res.getStatusCode().value();
                        String responseBody =
                            new String(res.getBody().readAllBytes(), StandardCharsets.UTF_8);
                        throw new RestApiException(
                            method + " " + uri + " -> HTTP " + status, status, responseBody);
                      }));
      log.debug(
          "{} {} OK ({} ms)",
          method,
          uri,
          Duration.ofNanos(System.nanoTime() - startedAt).toMillis());
      return result;
    } catch (RestApiException e) {
      log.debug("{} failed", e.getMessage());
      throw e;
    } catch (RestClientException e) {
      log.debug("{} {} failed: {}", method, uri, e.toString());
      throw new RestApiException(method + " " + uri + " failed: " + e.getMessage(), e);
    }
  }

  private static <T> T requireBody(HttpMethod method, URI uri, @Nullable T body) {
    if (body == null) {
      throw new RestApiException(method + " " + uri + " returned an empty body", null, null);
    }
    return body;
  }
}
