package it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction.document.KidExtractionDocument;
import it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction.mapper.KidExtractionDocumentMapper;
import it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction.repository.SpringDataKidExtractionRepository;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.KidExtraction;
import it.datafinance.scrape_engine.domain.model.KidExtractionStatus;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MongoKidExtractionRepositoryTest {

  @Mock private SpringDataKidExtractionRepository springDataRepository;

  private MongoKidExtractionRepository repository;

  @BeforeEach
  void setUp() {
    repository =
        new MongoKidExtractionRepository(springDataRepository, new KidExtractionDocumentMapper());
  }

  @Test
  void should_saveMappedDocumentAndReturnDomainWithId_when_saving() {
    KidExtraction extraction =
        new KidExtraction(
            null,
            Issuer.EURIZON,
            "f.pdf",
            "Fund",
            "IT0005506610",
            KidExtractionStatus.FAILED,
            null,
            null,
            "boom",
            1,
            null,
            null,
            null,
            Instant.EPOCH);
    given(springDataRepository.save(any(KidExtractionDocument.class)))
        .willAnswer(call -> {
          KidExtractionDocument d = call.getArgument(0);
          return new KidExtractionDocument(
              "generated-id",
              d.issuer(),
              d.fileName(),
              d.productName(),
              d.scrapedIsin(),
              d.status(),
              d.data(),
              d.refusal(),
              d.errorMessage(),
              d.promptVersion(),
              d.model(),
              d.responseId(),
              d.usage(),
              d.extractedAt());
        });

    KidExtraction saved = repository.save(extraction);

    ArgumentCaptor<KidExtractionDocument> captor =
        ArgumentCaptor.forClass(KidExtractionDocument.class);
    then(springDataRepository).should().save(captor.capture());
    assertSoftly(softly -> {
      softly.assertThat(captor.getValue().status()).isEqualTo("FAILED");
      softly.assertThat(captor.getValue().id()).isNull();
      softly.assertThat(saved.id()).isEqualTo("generated-id");
      softly.assertThat(saved.errorMessage()).isEqualTo("boom");
    });
  }
}
