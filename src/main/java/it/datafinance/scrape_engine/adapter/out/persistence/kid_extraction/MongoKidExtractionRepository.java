package it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction;

import it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction.mapper.KidExtractionDocumentMapper;
import it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction.repository.SpringDataKidExtractionRepository;
import it.datafinance.scrape_engine.application.port.out.KidExtractionRepository;
import it.datafinance.scrape_engine.domain.model.KidExtraction;
import org.springframework.stereotype.Component;

@Component
class MongoKidExtractionRepository implements KidExtractionRepository {

  private final SpringDataKidExtractionRepository repository;
  private final KidExtractionDocumentMapper mapper;

  MongoKidExtractionRepository(
      SpringDataKidExtractionRepository repository, KidExtractionDocumentMapper mapper) {
    this.repository = repository;
    this.mapper = mapper;
  }

  @Override
  public KidExtraction save(KidExtraction extraction) {
    return mapper.toDomain(repository.save(mapper.toDocument(extraction)));
  }
}
