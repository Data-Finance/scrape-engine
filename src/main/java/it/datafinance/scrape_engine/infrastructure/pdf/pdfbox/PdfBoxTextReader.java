package it.datafinance.scrape_engine.infrastructure.pdf.pdfbox;

import it.datafinance.scrape_engine.infrastructure.pdf.PdfTextReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

@Component
class PdfBoxTextReader implements PdfTextReader {

  @Override
  public String readText(byte[] pdf, int maxPages) {
    if (maxPages < 1) {
      throw new IllegalArgumentException("maxPages must be at least 1, was " + maxPages);
    }
    try (PDDocument document = Loader.loadPDF(pdf)) {
      PDFTextStripper stripper = new PDFTextStripper();
      stripper.setStartPage(1);
      stripper.setEndPage(maxPages);
      return stripper.getText(document);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read the text of the PDF", e);
    }
  }
}
