package it.datafinance.scrape_engine.infrastructure.pdf.pdfbox;

import it.datafinance.scrape_engine.infrastructure.pdf.PdfTrimmer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Component;

@Component
class PdfBoxTrimmer implements PdfTrimmer {

  @Override
  public byte[] keepFirstPages(byte[] pdf, int maxPages) {
    if (maxPages < 1) {
      throw new IllegalArgumentException("maxPages must be at least 1, was " + maxPages);
    }
    try (PDDocument document = Loader.loadPDF(pdf)) {
      int pages = document.getNumberOfPages();
      if (pages <= maxPages) {
        return pdf;
      }
      // Remove from the end so the indexes of the pages still to remove don't shift
      for (int i = pages - 1; i >= maxPages; i--) {
        document.removePage(i);
      }
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      document.save(out);
      return out.toByteArray();
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot trim the PDF to " + maxPages + " pages", e);
    }
  }
}
