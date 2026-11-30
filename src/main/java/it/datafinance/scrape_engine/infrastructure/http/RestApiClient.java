package it.datafinance.scrape_engine.infrastructure.http;

import java.net.URI;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;

/**
 * Client for JSON REST APIs. Request bodies are serialized and responses deserialized with Jackson.
 *
 * <p>Every method throws {@link RestApiException} when the call fails: a network error, a non-2xx
 * status or, for methods that return a value, an empty body.
 */
public interface RestApiClient {

  <T> T get(URI uri, Map<String, String> headers, Class<T> responseType);

  <T> T get(URI uri, Map<String, String> headers, ParameterizedTypeReference<T> responseType);

  <T> T post(URI uri, Map<String, String> headers, Object body, Class<T> responseType);

  <T> T put(URI uri, Map<String, String> headers, Object body, Class<T> responseType);

  void delete(URI uri, Map<String, String> headers);

  /**
   * POSTs raw bytes (e.g. a PDF) sent as-is with the given content type; the response is ignored.
   */
  void upload(URI uri, Map<String, String> headers, byte[] body, MediaType contentType);

  default <T> T get(URI uri, Class<T> responseType) {
    return get(uri, Map.of(), responseType);
  }

  default <T> T get(URI uri, ParameterizedTypeReference<T> responseType) {
    return get(uri, Map.of(), responseType);
  }

  default <T> T post(URI uri, Object body, Class<T> responseType) {
    return post(uri, Map.of(), body, responseType);
  }

  default <T> T put(URI uri, Object body, Class<T> responseType) {
    return put(uri, Map.of(), body, responseType);
  }

  default void delete(URI uri) {
    delete(uri, Map.of());
  }
}
