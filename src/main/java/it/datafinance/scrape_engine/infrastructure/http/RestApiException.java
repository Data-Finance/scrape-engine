package it.datafinance.scrape_engine.infrastructure.http;

import org.jspecify.annotations.Nullable;

/** A REST call failed. {@link #statusCode()} is set only when the server answered. */
public class RestApiException extends RuntimeException {

  private final @Nullable Integer statusCode;
  private final @Nullable String responseBody;

  public RestApiException(
      String message, @Nullable Integer statusCode, @Nullable String responseBody) {
    super(message);
    this.statusCode = statusCode;
    this.responseBody = responseBody;
  }

  public RestApiException(String message, Throwable cause) {
    super(message, cause);
    this.statusCode = null;
    this.responseBody = null;
  }

  public @Nullable Integer statusCode() {
    return statusCode;
  }

  public @Nullable String responseBody() {
    return responseBody;
  }
}
