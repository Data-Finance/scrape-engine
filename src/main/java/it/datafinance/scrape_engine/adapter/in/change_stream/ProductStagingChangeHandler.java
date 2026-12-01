package it.datafinance.scrape_engine.adapter.in.change_stream;

import com.mongodb.MongoBulkWriteException;
import com.mongodb.MongoException;
import com.mongodb.MongoServerException;
import com.mongodb.client.model.changestream.ChangeStreamDocument;
import it.datafinance.scrape_engine.adapter.in.change_stream.mapper.ProductStagingEventMapper;
import it.datafinance.scrape_engine.application.port.in.ApplyProductEventUseCase;
import it.datafinance.scrape_engine.domain.model.ProductEvent;
import java.util.List;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * Applies one inserted staging document and then saves the resume token. An event that cannot be
 * decoded or applied is logged and skipped, so it never blocks the stream. A database outage is
 * rethrown without saving the token: the stream is reopened from the last saved token and the event
 * delivered again.
 */
@Component
class ProductStagingChangeHandler {

  static final String STREAM = "product_staging";

  /** DocumentValidationFailure and DuplicateKey. */
  private static final List<Integer> DETERMINISTIC_WRITE_CODES = List.of(121, 11000);

  private static final Logger log = LoggerFactory.getLogger(ProductStagingChangeHandler.class);

  private final ProductStagingEventMapper mapper;
  private final ApplyProductEventUseCase applyEvent;
  private final ResumeTokenStore tokens;

  ProductStagingChangeHandler(
      ProductStagingEventMapper mapper,
      ApplyProductEventUseCase applyEvent,
      ResumeTokenStore tokens) {
    this.mapper = mapper;
    this.applyEvent = applyEvent;
    this.tokens = tokens;
  }

  void handle(ChangeStreamDocument<Document> change) {
    Document document = change.getFullDocument();
    if (document == null) {
      log.error("Staging change without a document skipped: {}", change.getDocumentKey());
    } else {
      apply(document);
    }
    if (Thread.currentThread().isInterrupted()) {
      throw new IllegalStateException("interrupted before the resume token was saved");
    }
    tokens.save(STREAM, change.getResumeToken());
  }

  private void apply(Document document) {
    ProductEvent event;
    try {
      event = mapper.toEvent(document);
    } catch (IllegalArgumentException e) {
      log.error("Staging event skipped, it cannot be decoded: {}", document.toJson(), e);
      return;
    }
    try {
      applyEvent.apply(event);
    } catch (RuntimeException e) {
      if (Thread.currentThread().isInterrupted() || !isDeterministic(e)) {
        throw e;
      }
      log.error("Staging event skipped, it cannot be applied: {}", event, e);
    }
  }

  /**
   * Failures that applying the same event again would repeat: invalid data, a rejected or duplicate
   * document, or a bug. A database or network failure is never one of them.
   */
  private static boolean isDeterministic(RuntimeException e) {
    if (e instanceof DataIntegrityViolationException) {
      return hasDeterministicWriteError(e);
    }
    return !(e instanceof DataAccessException) && !(e instanceof MongoException);
  }

  private static boolean hasDeterministicWriteError(Throwable failure) {
    for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
      if (cause instanceof MongoBulkWriteException bulk) {
        return !bulk.getWriteErrors().isEmpty()
            && bulk.getWriteErrors().stream()
                .allMatch(error -> DETERMINISTIC_WRITE_CODES.contains(error.getCode()));
      }
      if (cause instanceof MongoServerException server) {
        return DETERMINISTIC_WRITE_CODES.contains(server.getCode());
      }
    }
    return false;
  }
}
