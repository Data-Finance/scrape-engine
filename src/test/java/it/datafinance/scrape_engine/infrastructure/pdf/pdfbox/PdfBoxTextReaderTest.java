package it.datafinance.scrape_engine.infrastructure.pdf.pdfbox;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

class PdfBoxTextReaderTest {

  private final PdfBoxTextReader reader = new PdfBoxTextReader();

  @Test
  void should_readOnlyFirstPagesWithoutMetadata_when_pdfIsLonger() throws IOException {
    byte[] pdf = pdfWithPages("Data validità KID: 27/02/2026", "Second page", "Third page");

    String text = reader.readText(pdf, 2);

    assertSoftly(softly -> {
      softly.assertThat(text).contains("Data validità KID: 27/02/2026", "Second page");
      softly.assertThat(text).doesNotContain("Third page", "Metadata title");
    });
  }

  @Test
  void should_throwUncheckedIoException_when_bytesAreNotAPdf() {
    byte[] notAPdf = "not a pdf".getBytes(StandardCharsets.UTF_8);

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> reader.readText(notAPdf, 1))
            .isInstanceOf(UncheckedIOException.class));
  }

  @Test
  void should_reject_when_maxPagesIsZero() throws IOException {
    byte[] pdf = pdfWithPages("Only page");

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> reader.readText(pdf, 0))
            .isInstanceOf(IllegalArgumentException.class));
  }

  private static byte[] pdfWithPages(String... texts) throws IOException {
    try (PDDocument document = new PDDocument()) {
      PDDocumentInformation info = new PDDocumentInformation();
      info.setTitle("Metadata title");
      info.setCreationDate(Calendar.getInstance());
      document.setDocumentInformation(info);
      PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
      for (String text : texts) {
        PDPage page = new PDPage();
        document.addPage(page);
        try (PDPageContentStream content = new PDPageContentStream(document, page)) {
          content.beginText();
          content.setFont(font, 12);
          content.newLineAtOffset(50, 700);
          content.showText(text);
          content.endText();
        }
      }
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      document.save(out);
      return out.toByteArray();
    }
  }
}
