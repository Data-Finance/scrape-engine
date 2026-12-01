package it.datafinance.scrape_engine.adapter.in.change_stream;

import it.datafinance.scrape_engine.adapter.in.change_stream.document.ResumeTokenDocument;
import java.time.Clock;
import java.util.Optional;
import org.bson.BsonDocument;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/** Keeps the resume token of each change stream in {@code change_stream_tokens}. */
@Component
class ResumeTokenStore {

  private static final Logger log = LoggerFactory.getLogger(ResumeTokenStore.class);

  private final MongoOperations mongo;
  private final Clock clock;

  ResumeTokenStore(MongoOperations mongo, Clock clock) {
    this.mongo = mongo;
    this.clock = clock;
  }

  Optional<BsonDocument> load(String stream) {
    ResumeTokenDocument saved = mongo.findById(stream, ResumeTokenDocument.class);
    if (saved == null) {
      return Optional.empty();
    }
    try {
      return Optional.of(BsonDocument.parse(saved.token()));
    } catch (RuntimeException e) {
      log.warn("Resume token of {} cannot be parsed, starting from now", stream, e);
      clear(stream);
      return Optional.empty();
    }
  }

  void save(String stream, BsonDocument token) {
    mongo.save(new ResumeTokenDocument(stream, token.toJson(), clock.instant()));
  }

  void clear(String stream) {
    mongo.remove(Query.query(Criteria.where("_id").is(stream)), ResumeTokenDocument.class);
  }
}
