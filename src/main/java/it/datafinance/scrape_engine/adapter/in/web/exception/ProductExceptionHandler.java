package it.datafinance.scrape_engine.adapter.in.web.exception;

import it.datafinance.scrape_engine.adapter.in.web.exception.dto.ErrorResponseDto;
import it.datafinance.scrape_engine.application.exception.IssuerNotSupportedException;
import it.datafinance.scrape_engine.application.exception.ScrapeQueueFullException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Translates the failures of the product endpoints into error responses. */
@RestControllerAdvice(basePackages = "it.datafinance.scrape_engine.adapter.in.web.product")
class ProductExceptionHandler {

  @ExceptionHandler(UnknownIssuerException.class)
  ResponseEntity<ErrorResponseDto> handle(UnknownIssuerException exception) {
    return error(HttpStatus.NOT_FOUND, "ISSUER.NOT_FOUND", exception.getMessage());
  }

  @ExceptionHandler(ProductNotFoundException.class)
  ResponseEntity<ErrorResponseDto> handle(ProductNotFoundException exception) {
    return error(HttpStatus.NOT_FOUND, "PRODUCT.NOT_FOUND", exception.getMessage());
  }

  @ExceptionHandler(IssuerNotSupportedException.class)
  ResponseEntity<ErrorResponseDto> handle(IssuerNotSupportedException exception) {
    return error(HttpStatus.NOT_FOUND, "ISSUER.NOT_SUPPORTED", exception.getMessage());
  }

  @ExceptionHandler(ScrapeQueueFullException.class)
  ResponseEntity<ErrorResponseDto> handle(ScrapeQueueFullException exception) {
    return error(HttpStatus.SERVICE_UNAVAILABLE, "SCRAPE.QUEUE_FULL", exception.getMessage());
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<ErrorResponseDto> handle(MethodArgumentNotValidException exception) {
    String message =
        exception.getBindingResult().getAllErrors().stream()
            .findFirst()
            .map(e -> e.getDefaultMessage())
            .orElse("Invalid request");
    return error(HttpStatus.BAD_REQUEST, "REQUEST.INVALID", message);
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  ResponseEntity<ErrorResponseDto> handle(HttpMessageNotReadableException exception) {
    return error(HttpStatus.BAD_REQUEST, "REQUEST.INVALID", "Request body is missing or malformed");
  }

  private static ResponseEntity<ErrorResponseDto> error(
      HttpStatus status, String code, String message) {
    return ResponseEntity.status(status).body(new ErrorResponseDto(code, message));
  }
}
