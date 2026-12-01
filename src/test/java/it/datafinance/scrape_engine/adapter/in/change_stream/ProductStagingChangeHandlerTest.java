package it.datafinance.scrape_engine.adapter.in.change_stream;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.mongodb.MongoException;
import com.mongodb.MongoWriteException;
import com.mongodb.ServerAddress;
import com.mongodb.WriteError;
import com.mongodb.client.model.changestream.ChangeStreamDocument;
import it.datafinance.scrape_engine.adapter.in.change_stream.mapper.ProductStagingEventMapper;
import it.datafinance.scrape_engine.application.port.in.ApplyProductEventUseCase;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.ProductEvent;
import java.time.Instant;
import java.util.Date;
import org.bson.BsonDocument;
import org.bson.BsonString;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.mongodb.UncategorizedMongoDbException;

@ExtendWith(MockitoExtension.class)
class ProductStagingChangeHandlerTest {

  private static final BsonDocument TOKEN = new BsonDocument("_data", new BsonString("1"));
  private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");

  @Mock private ApplyProductEventUseCase applyEvent;
  @Mock private ResumeTokenStore tokens;
  @Mock private ChangeStreamDocument<Document> change;

  private ProductStagingChangeHandler handler() {
    return new ProductStagingChangeHandler(new ProductStagingEventMapper(), applyEvent, tokens);
  }

  private void insertOf(Document document) {
    given(change.getFullDocument()).willReturn(document);
    org.mockito.Mockito.lenient().when(change.getResumeToken()).thenReturn(TOKEN);
  }

  private static Document completed() {
    return new Document("type", "LISTING_COMPLETED")
        .append("runId", "run")
        .append("issuer", "UNICREDIT")
        .append("occurredAt", Date.from(NOW));
  }

  @Test
  void should_applyEventAndSaveToken_when_insertIsReceived() {
    insertOf(completed());

    handler().handle(change);

    verify(applyEvent).apply(new ProductEvent.ListingCompleted(Issuer.UNICREDIT, "run", NOW));
    verify(tokens).save("product_staging", TOKEN);
  }

  @Test
  void should_skipAndSaveToken_when_documentCannotBeDecoded() {
    insertOf(new Document("type", "WHATEVER"));

    handler().handle(change);

    verify(applyEvent, never()).apply(any());
    verify(tokens).save("product_staging", TOKEN);
  }

  @Test
  void should_skipAndSaveToken_when_applyFailsWithNonTransientError() {
    insertOf(completed());
    willThrow(new IllegalStateException("bug")).given(applyEvent).apply(any());

    handler().handle(change);

    verify(tokens).save("product_staging", TOKEN);
  }

  @Test
  void should_rethrowWithoutSavingToken_when_applyFailsWithResourceFailure() {
    insertOf(completed());
    willThrow(new DataAccessResourceFailureException("down")).given(applyEvent).apply(any());

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> handler().handle(change))
            .isInstanceOf(DataAccessResourceFailureException.class));
    verify(tokens, never()).save(any(), any());
  }

  @Test
  void should_rethrowWithoutSavingToken_when_applyFailsWithMongoException() {
    insertOf(completed());
    willThrow(new MongoException("down")).given(applyEvent).apply(any());

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> handler().handle(change))
            .isInstanceOf(MongoException.class));
    verify(tokens, never()).save(any(), any());
  }

  @Test
  void should_skipAndSaveToken_when_documentValidationRejectsTheWrite() {
    insertOf(completed());
    willThrow(new DataIntegrityViolationException("invalid", writeException(121)))
        .given(applyEvent)
        .apply(any());

    handler().handle(change);

    verify(tokens).save("product_staging", TOKEN);
  }

  @Test
  void should_rethrowWithoutSavingToken_when_writeFailsForAnotherReason() {
    insertOf(completed());
    willThrow(new DataIntegrityViolationException("write concern", writeException(64)))
        .given(applyEvent)
        .apply(any());

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> handler().handle(change))
            .isInstanceOf(DataIntegrityViolationException.class));
    verify(tokens, never()).save(any(), any());
  }

  @Test
  void should_rethrowWithoutSavingToken_when_failureIsUncategorized() {
    insertOf(completed());
    willThrow(new UncategorizedMongoDbException("interrupted", new RuntimeException()))
        .given(applyEvent)
        .apply(any());

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> handler().handle(change))
            .isInstanceOf(UncategorizedMongoDbException.class));
    verify(tokens, never()).save(any(), any());
  }

  @Test
  void should_notSaveToken_when_threadIsInterrupted() {
    insertOf(completed());
    Thread.currentThread().interrupt();
    try {
      assertSoftly(softly ->
          softly
              .assertThatThrownBy(() -> handler().handle(change))
              .isInstanceOf(RuntimeException.class));
    } finally {
      Thread.interrupted();
    }
    verify(tokens, never()).save(any(), any());
  }

  private static MongoWriteException writeException(int code) {
    return new MongoWriteException(
        new WriteError(code, "x", new BsonDocument()), new ServerAddress());
  }
}
