package it.datafinance.scrape_engine.application.port.out;

import it.datafinance.scrape_engine.domain.model.KidExtraction;

public interface KidExtractionRepository {

  KidExtraction save(KidExtraction extraction);
}
