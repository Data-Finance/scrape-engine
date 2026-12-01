package it.datafinance.scrape_engine.adapter.in.change_stream;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import it.datafinance.scrape_engine.adapter.in.change_stream.document.ResumeTokenDocument;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.bson.BsonDocument;
import org.bson.BsonString;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Query;

@ExtendWith(MockitoExtension.class)
class ResumeTokenStoreTest {

  private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");
  private static final BsonDocument TOKEN = new BsonDocument("_data", new BsonString("8264"));

  @Mock private MongoOperations mongo;

  private ResumeTokenStore store() {
    return new ResumeTokenStore(mongo, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void should_saveTokenAsJson_when_saving() {
    store().save("product_staging", TOKEN);

    ArgumentCaptor<ResumeTokenDocument> saved = ArgumentCaptor.forClass(ResumeTokenDocument.class);
    then(mongo).should().save(saved.capture());
    assertSoftly(softly ->
        softly
            .assertThat(saved.getValue())
            .isEqualTo(new ResumeTokenDocument("product_staging", TOKEN.toJson(), NOW)));
  }

  @Test
  void should_parseToken_when_loading() {
    given(mongo.findById("product_staging", ResumeTokenDocument.class))
        .willReturn(new ResumeTokenDocument("product_staging", TOKEN.toJson(), NOW));

    Optional<BsonDocument> token = store().load("product_staging");

    assertSoftly(softly -> softly.assertThat(token).contains(TOKEN));
  }

  @Test
  void should_returnEmpty_when_noTokenIsStored() {
    assertSoftly(softly -> softly.assertThat(store().load("product_staging")).isEmpty());
  }

  @Test
  void should_removeToken_when_clearing() {
    store().clear("product_staging");

    then(mongo)
        .should()
        .remove(any(Query.class), org.mockito.ArgumentMatchers.eq(ResumeTokenDocument.class));
  }

  @Test
  void should_treatAsNoToken_when_storedTokenCannotBeParsed() {
    given(mongo.findById("product_staging", ResumeTokenDocument.class))
        .willReturn(new ResumeTokenDocument("product_staging", "not json", NOW));

    Optional<BsonDocument> token = store().load("product_staging");

    assertSoftly(softly -> softly.assertThat(token).isEmpty());
    then(mongo)
        .should()
        .remove(any(Query.class), org.mockito.ArgumentMatchers.eq(ResumeTokenDocument.class));
  }
}
