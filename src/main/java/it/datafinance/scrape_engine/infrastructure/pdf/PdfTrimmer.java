package it.datafinance.scrape_engine.infrastructure.pdf;

public interface PdfTrimmer {

  /**
   * Returns a copy of the PDF holding only its first {@code maxPages} pages. A PDF that is already
   * short enough comes back unchanged.
   *
   * @throws java.io.UncheckedIOException if the bytes are not a readable PDF
   */
  byte[] keepFirstPages(byte[] pdf, int maxPages);
}
