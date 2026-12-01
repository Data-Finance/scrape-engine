package it.datafinance.scrape_engine.adapter.in.change_stream;

import static it.datafinance.scrape_engine.adapter.in.change_stream.ProductStagingChangeHandler.STREAM;

import com.mongodb.MongoServerException;
import com.mongodb.client.ChangeStreamIterable;
import com.mongodb.client.MongoChangeStreamCursor;
import com.mongodb.client.model.Aggregates;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.changestream.ChangeStreamDocument;
import com.mongodb.client.model.changestream.OperationType;
import it.datafinance.scrape_engine.adapter.in.change_stream.config.ProductStagingWatcherProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.bson.BsonDocument;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.stereotype.Component;

/**
 * Watches inserts in {@code product_staging} on a virtual thread and hands each one to the handler,
 * in the order they were written. It resumes from the saved token, and starts from now when there
 * is none or when the saved one is no longer in the oplog (events in that gap are applied by the
 * next sync and scrape). It starts last and stops first, before the Mongo client closes. Meant for
 * a single application instance.
 */
@Component
@ConditionalOnProperty(
    name = "products.change-stream.enabled",
    havingValue = "true",
    matchIfMissing = true)
class ProductStagingWatcher implements SmartLifecycle {

  private static final Logger log = LoggerFactory.getLogger(ProductStagingWatcher.class);

  /** ChangeStreamHistoryLost and ChangeStreamFatalError. */
  private static final List<Integer> HISTORY_LOST_CODES = List.of(286, 280);

  /** InvalidResumeToken. */
  private static final int INVALID_RESUME_TOKEN = 260;

  private final MongoOperations mongo;
  private final ResumeTokenStore tokens;
  private final ProductStagingChangeHandler handler;
  private final ProductStagingWatcherProperties properties;

  private volatile @Nullable Thread thread;
  private volatile CountDownLatch stopSignal = new CountDownLatch(0);

  ProductStagingWatcher(
      MongoOperations mongo,
      ResumeTokenStore tokens,
      ProductStagingChangeHandler handler,
      ProductStagingWatcherProperties properties) {
    this.mongo = mongo;
    this.tokens = tokens;
    this.handler = handler;
    this.properties = properties;
  }

  @Override
  public synchronized void start() {
    if (thread != null) {
      if (thread.isAlive()) {
        return;
      }
      thread = null;
    }
    CountDownLatch stop = new CountDownLatch(1);
    stopSignal = stop;
    thread = Thread.ofVirtual().name("product-staging-watcher").start(() -> run(stop));
    log.info("Watching product_staging for changes");
  }

  @Override
  public synchronized void stop() {
    Thread running = thread;
    if (running == null) {
      return;
    }
    stopSignal.countDown();
    try {
      running.join(properties.stopTimeout());
      if (running.isAlive()) {
        running.interrupt();
        running.join(properties.stopTimeout());
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      running.interrupt();
    }
    if (running.isAlive()) {
      // Kept, so that start() does not run a second watcher beside it
      log.error("The product staging watcher did not stop");
    } else {
      thread = null;
    }
  }

  @Override
  public boolean isRunning() {
    Thread running = thread;
    return running != null && running.isAlive();
  }

  /** The loop never ends before a stop is requested, whatever goes wrong inside. */
  private void run(CountDownLatch stop) {
    while (stop.getCount() > 0) {
      try {
        watchOnce(stop);
        if (stop.getCount() > 0) {
          log.warn("Change stream closed by the server, reopening in {}", properties.retryDelay());
          await(stop);
        }
      } catch (MongoServerException e) {
        recover(stop, e);
      } catch (RuntimeException e) {
        pause(stop, e);
      } catch (Throwable t) {
        log.error("Change stream failed unexpectedly", t);
        await(stop);
      }
    }
  }

  private void recover(CountDownLatch stop, MongoServerException e) {
    boolean historyLost = HISTORY_LOST_CODES.contains(e.getCode());
    if (!historyLost && e.getCode() != INVALID_RESUME_TOKEN) {
      pause(stop, e);
      return;
    }
    if (historyLost) {
      log.error(
          "Change stream resume point lost ({}); restarting from now. Events since the last saved"
              + " token are not applied until the next sync and scrape",
          e.getCode(),
          e);
    } else {
      log.warn("Saved change stream resume token is invalid; restarting from now", e);
    }
    try {
      tokens.clear(STREAM);
    } catch (RuntimeException clearFailure) {
      pause(stop, clearFailure);
    }
  }

  private void pause(CountDownLatch stop, RuntimeException e) {
    if (stop.getCount() == 0) {
      return;
    }
    log.warn("Change stream failed, retrying in {}", properties.retryDelay(), e);
    await(stop);
  }

  private void await(CountDownLatch stop) {
    try {
      stop.await(properties.retryDelay().toMillis(), TimeUnit.MILLISECONDS);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      stop.countDown();
    }
  }

  /**
   * Reads the stream until it is stopped, invalidated or closed by the server. Failures propagate
   * to the caller.
   */
  void watchOnce(CountDownLatch stop) {
    Optional<BsonDocument> token = tokens.load(STREAM);
    ChangeStreamIterable<Document> changes =
        mongo
            .getCollection("product_staging")
            .watch(List.of(Aggregates.match(Filters.in("operationType", "insert", "invalidate"))))
            .maxAwaitTime(properties.maxAwaitTime().toMillis(), TimeUnit.MILLISECONDS);
    if (token.isPresent()) {
      changes = changes.startAfter(token.get());
    }
    Instant lastSave = Instant.now();
    @Nullable BsonDocument lastSaved = token.orElse(null);
    try (MongoChangeStreamCursor<ChangeStreamDocument<Document>> cursor = changes.cursor()) {
      while (stop.getCount() > 0) {
        ChangeStreamDocument<Document> change = cursor.tryNext();
        if (change == null) {
          if (cursor.getServerCursor() == null) {
            return;
          }
          BsonDocument current = cursor.getResumeToken();
          if (current != null
              && !current.equals(lastSaved)
              && Duration.between(lastSave, Instant.now())
                      .compareTo(properties.idleTokenSaveInterval())
                  >= 0) {
            tokens.save(STREAM, current);
            lastSaved = current;
            lastSave = Instant.now();
          }
        } else if (change.getOperationType() == OperationType.INVALIDATE) {
          log.warn("Change stream invalidated; restarting from now");
          tokens.clear(STREAM);
          return;
        } else {
          handler.handle(change);
          lastSaved = change.getResumeToken();
          lastSave = Instant.now();
        }
      }
    }
  }
}
