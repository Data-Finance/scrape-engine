package it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction.mapper;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction.document.KidExtractionDocument;
import it.datafinance.scrape_engine.domain.model.KidData;
import it.datafinance.scrape_engine.domain.model.KidExtraction;
import it.datafinance.scrape_engine.domain.model.KidExtractionStatus;
import it.datafinance.scrape_engine.domain.model.TokenUsage;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class KidExtractionDocumentMapperTest {

  private final KidExtractionDocumentMapper mapper = new KidExtractionDocumentMapper();

  @Test
  void should_roundTripSuccess_when_mappingToDocumentAndBack() {
    KidExtraction extraction =
        new KidExtraction(
            "id-1",
            "f.pdf",
            "Fund",
            "IT0005506610",
            KidExtractionStatus.SUCCESS,
            new KidData(
                "Fund",
                LocalDate.parse("2026-02-14"),
                "IT0005506610",
                3,
                5,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                new BigDecimal("1.52"),
                new BigDecimal("0.1")),
            null,
            null,
            "gpt-6-luna",
            "resp_abc",
            new TokenUsage(1, 2, 3),
            Instant.parse("2026-11-28T10:00:00Z"));

    KidExtractionDocument document = mapper.toDocument(extraction);
    KidExtraction back = mapper.toDomain(document);

    assertSoftly(softly -> {
      softly.assertThat(document.status()).isEqualTo("SUCCESS");
      softly.assertThat(document.data().validityDate()).isEqualTo("2026-02-14");
      softly.assertThat(back).isEqualTo(extraction);
    });
  }

  @Test
  void should_mapNulls_when_failedHasNoDataNorUsage() {
    KidExtraction failed =
        new KidExtraction(
            null,
            "f.pdf",
            "Fund",
            "IT0005506610",
            KidExtractionStatus.FAILED,
            null,
            null,
            "boom",
            null,
            null,
            null,
            Instant.EPOCH);

    KidExtractionDocument document = mapper.toDocument(failed);

    assertSoftly(softly -> {
      softly.assertThat(document.data()).isNull();
      softly.assertThat(document.usage()).isNull();
      softly.assertThat(mapper.toDomain(document)).isEqualTo(failed);
    });
  }
}
