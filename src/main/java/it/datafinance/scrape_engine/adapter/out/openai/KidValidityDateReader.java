package it.datafinance.scrape_engine.adapter.out.openai;

import it.datafinance.scrape_engine.infrastructure.pdf.PdfTextReader;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Reads the KID validity date straight from the PDF text, without the LLM. The date is printed in
 * the header under "Prodotto: ...", as {@code Data validità KID: dd/MM/yyyy}.
 */
@Component
class KidValidityDateReader {

  private static final Logger log = LoggerFactory.getLogger(KidValidityDateReader.class);

  // Only the first KID of the file counts, and its header is on page 1
  private static final int HEADER_PAGES = 1;

  private static final Pattern VALIDITY_DATE =
      Pattern.compile(
          "Data\\s+(?:di\\s+)?validit\\S*\\s+(?:del\\s+)?KID\\s*:?\\s*(\\d{1,2}/\\d{1,2}/\\d{4})",
          Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

  private static final DateTimeFormatter FORMAT =
      DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(ResolverStyle.STRICT);

  private final PdfTextReader pdfTextReader;

  KidValidityDateReader(PdfTextReader pdfTextReader) {
    this.pdfTextReader = pdfTextReader;
  }

  /** Returns the validity date of the first KID in the PDF, or empty if it can't be found. */
  Optional<LocalDate> read(String fileName, byte[] pdf) {
    String text;
    try {
      text = pdfTextReader.readText(pdf, HEADER_PAGES);
    } catch (UncheckedIOException | IllegalArgumentException e) {
      log.warn("Cannot read the text of {} to find the KID validity date", fileName, e);
      return Optional.empty();
    }
    Matcher matcher = VALIDITY_DATE.matcher(text);
    if (!matcher.find()) {
      log.debug("No 'Data validità KID' found in {}", fileName);
      return Optional.empty();
    }
    try {
      return Optional.of(LocalDate.parse(matcher.group(1), FORMAT));
    } catch (DateTimeParseException e) {
      log.warn("Invalid KID validity date '{}' in {}", matcher.group(1), fileName);
      return Optional.empty();
    }
  }
}
