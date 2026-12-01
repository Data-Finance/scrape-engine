package it.datafinance.scrape_engine.adapter.in.change_stream.document;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Where a change stream stopped, like a consumer offset.
 *
 * @param id the stream's name
 * @param token the resume token as extended JSON
 */
@Document(ResumeTokenDocument.COLLECTION)
public record ResumeTokenDocument(@Id String id, String token, Instant updatedAt) {

  public static final String COLLECTION = "change_stream_tokens";
}
