package it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction.repository;

import it.datafinance.scrape_engine.adapter.out.persistence.kid_extraction.document.KidExtractionDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface SpringDataKidExtractionRepository
    extends MongoRepository<KidExtractionDocument, String> {}
