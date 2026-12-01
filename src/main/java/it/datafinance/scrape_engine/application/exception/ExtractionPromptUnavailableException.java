package it.datafinance.scrape_engine.application.exception;

/**
 * No usable extraction prompt for an issuer: none is active, the active one is invalid or the
 * prompt store cannot be read. The KID is stored as FAILED with this message.
 */
public class ExtractionPromptUnavailableException extends KidExtractionException {

  public ExtractionPromptUnavailableException(String message) {
    super(message);
  }

  public ExtractionPromptUnavailableException(String message, Throwable cause) {
    super(message, cause);
  }
}
