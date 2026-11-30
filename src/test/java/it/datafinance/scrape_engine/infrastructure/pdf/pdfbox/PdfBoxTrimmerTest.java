package it.datafinance.scrape_engine.infrastructure.pdf.pdfbox;

import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.junit.jupiter.api.Test;

class PdfBoxTrimmerTest {

  private final PdfBoxTrimmer trimmer = new PdfBoxTrimmer();

  @Test
  void should_keepOnlyFirstPagesInOrder_when_pdfIsLonger() throws IOException {
    byte[] trimmed = trimmer.keepFirstPages(pdfWithPages(6), 4);

    try (PDDocument document = Loader.loadPDF(trimmed)) {
      assertSoftly(softly -> {
        softly.assertThat(document.getNumberOfPages()).isEqualTo(4);
        // Each test page has a distinct width (100 + index), so order is checkable
        for (int i = 0; i < 4; i++) {
          softly.assertThat(document.getPage(i).getMediaBox().getWidth()).isEqualTo(100f + i);
        }
      });
    }
  }

  @Test
  void should_returnSameBytes_when_pdfHasAtMostMaxPages() throws IOException {
    byte[] pdf = pdfWithPages(3);

    byte[] trimmed = trimmer.keepFirstPages(pdf, 4);

    assertSoftly(softly -> softly.assertThat(trimmed).isSameAs(pdf));
  }

  @Test
  void should_throwUncheckedIo_when_bytesAreNotAPdf() {
    Throwable thrown =
        catchThrowable(
            () -> trimmer.keepFirstPages("not a pdf".getBytes(StandardCharsets.UTF_8), 4));

    assertSoftly(softly -> softly.assertThat(thrown).isInstanceOf(UncheckedIOException.class));
  }

  @Test
  void should_throwIllegalArgument_when_maxPagesIsNotPositive() throws IOException {
    byte[] pdf = pdfWithPages(1);

    Throwable thrown = catchThrowable(() -> trimmer.keepFirstPages(pdf, 0));

    assertSoftly(softly -> softly.assertThat(thrown).isInstanceOf(IllegalArgumentException.class));
  }

  private static byte[] pdfWithPages(int pages) throws IOException {
    try (PDDocument document = new PDDocument()) {
      for (int i = 0; i < pages; i++) {
        document.addPage(new PDPage(new PDRectangle(100f + i, 100f)));
      }
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      document.save(out);
      return out.toByteArray();
    }
  }
}
