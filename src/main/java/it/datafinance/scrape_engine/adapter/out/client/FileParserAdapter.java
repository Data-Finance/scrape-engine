package it.datafinance.scrape_engine.adapter.out.client;

import it.datafinance.scrape_engine.application.port.out.FileParserPort;
import it.datafinance.scrape_engine.infrastructure.http.RestApiClient;
import it.datafinance.scrape_engine.infrastructure.pdf.PdfTrimmer;
import it.datafinance.scrape_engine.infrastructure.scraper.model.ScrapedProduct;
import java.net.URI;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

@Component
class FileParserAdapter implements FileParserPort {

  private static final Logger log = LoggerFactory.getLogger(FileParserAdapter.class);

  private final RestApiClient restApiClient;
  private final PdfTrimmer pdfTrimmer;
  private final URI extractUrl;
  private final int maxPages;

  FileParserAdapter(
      RestApiClient restApiClient,
      PdfTrimmer pdfTrimmer,
      @Value("${file-parser.extract-url}") URI extractUrl,
      @Value("${file-parser.max-pages}") int maxPages) {
    this.restApiClient = restApiClient;
    this.pdfTrimmer = pdfTrimmer;
    this.extractUrl = extractUrl;
    this.maxPages = maxPages;
  }

  @Override
  public void sendFileToParse(ScrapedProduct scrapedProduct) {
    String fileName = scrapedProduct.file().fileName();
    log.info("Start parsing {}", fileName);
    // The PDF goes as the raw body; its name travels in Content-Disposition
    String disposition = ContentDisposition.attachment().filename(fileName).build().toString();
    restApiClient.upload(
        extractUrl,
        Map.of(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE),
        pdfTrimmer.keepFirstPages(scrapedProduct.file().data(), maxPages),
        MediaType.APPLICATION_PDF);
    log.info("Successfully parsed {}", fileName);
  }
}
