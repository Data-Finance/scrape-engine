package it.datafinance.scrape_engine.adapter.in.change_stream;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import com.mongodb.MongoCommandException;
import com.mongodb.ServerAddress;
import com.mongodb.ServerCursor;
import com.mongodb.client.ChangeStreamIterable;
import com.mongodb.client.MongoChangeStreamCursor;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.changestream.ChangeStreamDocument;
import com.mongodb.client.model.changestream.OperationType;
import it.datafinance.scrape_engine.adapter.in.change_stream.config.ProductStagingWatcherProperties;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.bson.BsonDocument;
import org.bson.BsonInt32;
import org.bson.BsonString;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.mongodb.core.MongoOperations;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProductStagingWatcherTest {

  private static final long WAIT_MILLIS = 10_000;
  private static final BsonDocument TOKEN = new BsonDocument("_data", new BsonString("1"));

  @Mock private MongoOperations mongo;
  @Mock private MongoCollection<Document> collection;
  @Mock private ChangeStreamIterable<Document> iterable;
  @Mock private MongoChangeStreamCursor<ChangeStreamDocument<Document>> cursor;
  @Mock private ResumeTokenStore tokens;
  @Mock private ProductStagingChangeHandler handler;
  @Mock private ChangeStreamDocument<Document> change;

  private ProductStagingWatcher watcher;

  private static ProductStagingWatcherProperties properties(Duration idleTokenSaveInterval) {
    return new ProductStagingWatcherProperties(
        Duration.ofMillis(10), Duration.ofMillis(10), idleTokenSaveInterval, Duration.ofSeconds(5));
  }

  @BeforeEach
  void setUp() {
    given(mongo.getCollection("product_staging")).willReturn(collection);
    given(collection.watch(anyList())).willReturn(iterable);
    given(iterable.maxAwaitTime(anyLong(), any(TimeUnit.class))).willReturn(iterable);
    given(iterable.startAfter(any(BsonDocument.class))).willReturn(iterable);
    given(iterable.cursor()).willReturn(cursor);
    given(tokens.load("product_staging")).willReturn(Optional.empty());
    given(cursor.getServerCursor()).willReturn(new ServerCursor(1L, new ServerAddress()));
    watcher = new ProductStagingWatcher(mongo, tokens, handler, properties(Duration.ofMillis(1)));
  }

  @AfterEach
  void tearDown() {
    watcher.stop();
  }

  /** The cursor delivers the changes, then nothing, and stops the watcher after the given polls. */
  @SafeVarargs
  private CountDownLatch stopAfterPolls(int polls, ChangeStreamDocument<Document>... changes) {
    CountDownLatch stop = new CountDownLatch(1);
    AtomicInteger calls = new AtomicInteger();
    given(cursor.tryNext())
        .willAnswer(invocation -> {
          int call = calls.incrementAndGet();
          if (call > polls) {
            stop.countDown();
            return null;
          }
          Thread.sleep(3);
          return call <= changes.length ? changes[call - 1] : null;
        });
    return stop;
  }

  @Test
  void should_watchInsertsFromNow_when_noTokenIsStored() {
    CountDownLatch stop = stopAfterPolls(1);

    watcher.watchOnce(stop);

    verify(collection).watch(anyList());
    verify(iterable, never()).startAfter(any(BsonDocument.class));
  }

  @Test
  void should_startAfterStoredToken_when_tokenIsStored() {
    given(tokens.load("product_staging")).willReturn(Optional.of(TOKEN));
    CountDownLatch stop = stopAfterPolls(1);

    watcher.watchOnce(stop);

    verify(iterable).startAfter(TOKEN);
  }

  @Test
  @SuppressWarnings("unchecked")
  void should_handleChange_when_insertArrives() {
    CountDownLatch stop = stopAfterPolls(2, change);

    watcher.watchOnce(stop);

    verify(handler).handle(change);
  }

  @Test
  @SuppressWarnings("unchecked")
  void should_clearTokenAndReturn_when_streamIsInvalidated() {
    given(change.getOperationType()).willReturn(OperationType.INVALIDATE);
    CountDownLatch stop = stopAfterPolls(5, change);

    watcher.watchOnce(stop);

    verify(tokens).clear("product_staging");
    verify(handler, never()).handle(any());
  }

  @Test
  void should_return_when_serverClosesTheCursor() {
    given(cursor.getServerCursor()).willReturn(null);
    CountDownLatch stop = stopAfterPolls(5);

    watcher.watchOnce(stop);

    verify(cursor).close();
    verify(tokens, never()).save(any(), any());
  }

  @Test
  void should_saveIdleToken_when_noEventsArriveForInterval() {
    given(cursor.getResumeToken()).willReturn(TOKEN);
    CountDownLatch stop = stopAfterPolls(10);

    watcher.watchOnce(stop);

    verify(tokens, atLeastOnce()).save("product_staging", TOKEN);
  }

  @Test
  void should_notSaveIdleToken_when_intervalHasNotElapsed() {
    ProductStagingWatcher slow =
        new ProductStagingWatcher(mongo, tokens, handler, properties(Duration.ofHours(1)));
    given(cursor.getResumeToken()).willReturn(TOKEN);
    CountDownLatch stop = stopAfterPolls(5);

    slow.watchOnce(stop);

    verify(tokens, never()).save(any(), any());
  }

  @ParameterizedTest
  @ValueSource(ints = {286, 280, 260})
  void should_clearTokenAndReopen_when_resumePointIsUnusable(int code) {
    given(tokens.load("product_staging")).willReturn(Optional.of(TOKEN));
    given(iterable.cursor()).willThrow(commandException(code)).willReturn(cursor);
    pollForever();

    watcher.start();

    verify(tokens, timeout(WAIT_MILLIS)).clear("product_staging");
    verify(iterable, timeout(WAIT_MILLIS).atLeast(2)).cursor();
  }

  @Test
  void should_keepWatching_when_clearingTheTokenFails() {
    given(tokens.load("product_staging")).willReturn(Optional.of(TOKEN));
    given(iterable.cursor()).willThrow(commandException(286)).willReturn(cursor);
    willThrow(new IllegalStateException("db down")).given(tokens).clear("product_staging");
    pollForever();

    watcher.start();

    verify(iterable, timeout(WAIT_MILLIS).atLeast(2)).cursor();
    assertSoftly(softly -> softly.assertThat(watcher.isRunning()).isTrue());
  }

  @Test
  void should_keepWatching_when_anErrorIsThrown() {
    given(iterable.cursor()).willThrow(new AssertionError("boom")).willReturn(cursor);
    pollForever();

    watcher.start();

    verify(iterable, timeout(WAIT_MILLIS).atLeast(2)).cursor();
    assertSoftly(softly -> softly.assertThat(watcher.isRunning()).isTrue());
  }

  @Test
  void should_retryAfterDelay_when_cursorFails() {
    given(iterable.cursor()).willThrow(new IllegalStateException("down")).willReturn(cursor);
    pollForever();

    watcher.start();

    verify(iterable, timeout(WAIT_MILLIS).atLeast(2)).cursor();
    verify(tokens, never()).clear(any());
  }

  @Test
  void should_stopAndCloseCursor_when_stopIsCalled() {
    pollForever();
    watcher.start();
    verify(cursor, timeout(WAIT_MILLIS).atLeastOnce()).tryNext();

    watcher.stop();

    verify(cursor, atLeastOnce()).close();
    assertSoftly(softly -> softly.assertThat(watcher.isRunning()).isFalse());
  }

  @Test
  void should_startOnlyOnce_when_startIsCalledTwice() {
    pollForever();

    watcher.start();
    watcher.start();

    verify(cursor, timeout(WAIT_MILLIS).atLeastOnce()).tryNext();
    verify(collection, timeout(WAIT_MILLIS).times(1)).watch(anyList());
    assertSoftly(softly -> softly.assertThat(watcher.isRunning()).isTrue());
  }

  private void pollForever() {
    given(cursor.tryNext())
        .willAnswer(invocation -> {
          Thread.sleep(5);
          return null;
        });
  }

  private static MongoCommandException commandException(int code) {
    return new MongoCommandException(
        new BsonDocument("code", new BsonInt32(code)).append("errmsg", new BsonString("x")),
        new ServerAddress());
  }
}
