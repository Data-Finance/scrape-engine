package it.datafinance.scrape_engine.adapter.out.openai;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class KidValidityDateReaderTest {

  private static final byte[] PDF = "pdf".getBytes();

  // Header of a real Eurizon KID, as PDFBox extracts it
  private static final String EURIZON_HEADER =
      """
      1 / 3
      Documento contenente le Informazioni Chiave (KID)
      Prodotto: Eurizon Investo Smart 10 - Investimento in unica soluzione
      Società di Gestione: Eurizon Capital SGR SpA (la "SGR"), appartenente al Gruppo Bancario
      ISIN Portatore: IT0005506610
      Per ulteriori informazioni chiamare il numero: 02/8810.8810
      Data validità KID: 04/02/2025
      Cos'è questo prodotto?
      Periodo di detenzione raccomandato: 3 anni
      """;

  private static Optional<LocalDate> read(String text) {
    return new KidValidityDateReader((pdf, maxPages) -> text).read("kid.pdf", PDF);
  }

  @Test
  void should_readDayBeforeMonth_when_headerHasValidityDate() {
    Optional<LocalDate> date = read(EURIZON_HEADER);

    assertSoftly(softly -> softly.assertThat(date).contains(LocalDate.of(2025, 2, 4)));
  }

  @Test
  void should_takeFirstKidDate_when_fileHoldsSeveralKids() {
    String text =
        EURIZON_HEADER
            + "Prodotto: Eurizon Investo Smart 10 - Piano di Accumulo\nData validità KID: 27/02/2026\n";

    Optional<LocalDate> date = read(text);

    assertSoftly(softly -> softly.assertThat(date).contains(LocalDate.of(2025, 2, 4)));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "Data validità KID: 4/2/2025",
        "DATA VALIDITÀ KID 04/02/2025",
        "Data di validità del KID: 04/02/2025",
        "Data validita' KID: 04/02/2025"
      })
  void should_readDate_when_labelHasMinorVariations(String line) {
    Optional<LocalDate> date = read("Prodotto: X\n" + line + "\n");

    assertSoftly(softly -> softly.assertThat(date).contains(LocalDate.of(2025, 2, 4)));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "Prodotto: X\nPeriodo di detenzione raccomandato: 3 anni\n",
        "Prodotto: X\nData validità KID: 31/02/2026\n",
        "Prodotto: X\nAggiornato al 04/02/2025\n"
      })
  void should_returnEmpty_when_validityDateIsMissingOrInvalid(String text) {
    Optional<LocalDate> date = read(text);

    assertSoftly(softly -> softly.assertThat(date).isEmpty());
  }

  @Test
  void should_returnEmpty_when_pdfIsUnreadable() {
    KidValidityDateReader reader =
        new KidValidityDateReader((pdf, maxPages) -> {
          throw new UncheckedIOException(new IOException("broken"));
        });

    Optional<LocalDate> date = reader.read("kid.pdf", PDF);

    assertSoftly(softly -> softly.assertThat(date).isEmpty());
  }
}
