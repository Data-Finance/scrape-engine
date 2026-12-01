package it.datafinance.scrape_engine.adapter.out.persistence.product_staging;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import it.datafinance.scrape_engine.adapter.out.persistence.product_staging.document.ProductStagingDocument;
import it.datafinance.scrape_engine.adapter.out.persistence.product_staging.mapper.ProductStagingDocumentMapper;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.ProductEvent;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.BulkOperations.BulkMode;
import org.springframework.data.mongodb.core.MongoOperations;

@ExtendWith(MockitoExtension.class)
class MongoProductStagingTest {

  @Mock private MongoOperations mongo;
  @Mock private BulkOperations bulk;

  @Test
  @SuppressWarnings("unchecked")
  void should_insertInOneOrderedBulk_when_appending() {
    given(mongo.bulkOps(BulkMode.ORDERED, ProductStagingDocument.class)).willReturn(bulk);
    given(bulk.insert(org.mockito.ArgumentMatchers.anyList())).willReturn(bulk);
    ProductEvent event =
        new ProductEvent.ListingCompleted(
            Issuer.UNICREDIT, "run", Instant.parse("2026-12-01T09:00:00Z"));

    new MongoProductStaging(mongo, new ProductStagingDocumentMapper()).append(List.of(event));

    ArgumentCaptor<List<ProductStagingDocument>> inserted = ArgumentCaptor.forClass(List.class);
    then(bulk).should().insert(inserted.capture());
    then(bulk).should().execute();
    assertSoftly(softly ->
        softly
            .assertThat(inserted.getValue())
            .extracting("type")
            .containsExactly("LISTING_COMPLETED"));
  }

  @Test
  void should_notWrite_when_thereAreNoEvents() {
    new MongoProductStaging(mongo, new ProductStagingDocumentMapper()).append(List.of());

    then(mongo).shouldHaveNoInteractions();
  }
}
