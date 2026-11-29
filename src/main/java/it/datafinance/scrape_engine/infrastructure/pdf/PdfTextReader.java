package it.datafinance.scrape_engine.infrastructure.pdf;

public interface PdfTextReader {

  /**
   * Returns the text of the first {@code maxPages} pages of the PDF, in reading order. The PDF
   * metadata (title, dates, ...) is not included.
   *
   * @throws java.io.UncheckedIOException if the bytes are not a readable PDF
   */
  String readText(byte[] pdf, int maxPages);
}
