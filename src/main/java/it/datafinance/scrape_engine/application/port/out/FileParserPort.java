package it.datafinance.scrape_engine.application.port.out;

import it.datafinance.scrape_engine.infrastructure.scraper.model.ScrapedProduct;

public interface FileParserPort {

  void sendFileToParse(ScrapedProduct scrapedProduct);
}
