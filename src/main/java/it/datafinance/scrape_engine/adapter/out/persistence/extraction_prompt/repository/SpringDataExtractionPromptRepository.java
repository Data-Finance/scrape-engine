package it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.repository;

import it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt.document.ExtractionPromptDocument;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface SpringDataExtractionPromptRepository
    extends MongoRepository<ExtractionPromptDocument, String> {

  Optional<ExtractionPromptDocument> findFirstByIssuerAndActiveTrueOrderByVersionDesc(
      String issuer);

  boolean existsByIssuer(String issuer);
}
