package it.datafinance.scrape_engine.adapter.out.persistence.extraction_prompt;

import it.datafinance.scrape_engine.domain.model.ExtractionPrompt;
import it.datafinance.scrape_engine.domain.model.Issuer;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * The prompts used when {@code extraction_prompts} has no usable one for an issuer, and inserted as
 * version 1 by {@link ExtractionPromptSeeder} the first time an issuer is seen.
 *
 * <p>After that first boot Mongo wins: changing these texts has no effect on the stored prompts.
 * They are kept identical to the version 1 documents of {@code
 * scripts/mongo/init-extraction-prompts.js}.
 */
@Component
class DefaultExtractionPrompts {

  private static final int VERSION = 1;
  private static final String MODEL = "gpt-6-luna";
  private static final String REASONING_EFFORT = "none";
  private static final int MAX_OUTPUT_TOKENS = 512;
  private static final int MAX_PAGES = 3;

  private static final String EURIZON_SYSTEM_PROMPT =
      """
      You are a precise data extraction engine for PRIIPs Key Information Documents (KID) \
      written in Italian. You return only the fields defined by the JSON schema.

      Rules:
      - The file may contain several KIDs one after the other (e.g. lump-sum investment and \
      savings plan, each numbered '1 / 3', '2 / 3', ...). Extract the data of the first KID \
      only.
      - Extract values exactly as stated in the document. Never guess, estimate or compute a \
      value that is not written in the document.
      - Use only the visible content of the document pages. Ignore the PDF metadata (title, \
      author, subject, keywords, creator, producer, creation and modification dates) and the \
      file name: they are not part of the KID and must never be used as a source for any \
      field, in particular for the validity date.
      - Numbers use the Italian format: the comma is the decimal separator and the dot is \
      the thousands separator. Return percentages as plain numbers without the % sign \
      ('3,5%' -> 3.5, '0,10%' -> 0.1, '1.234,5' -> 1234.5). Do not convert percentages to \
      fractions.
      - Costs come from the 'Composizione dei costi' table. Take the percentage, never the \
      euro amount shown for the example investment, and ignore the 'Andamento dei costi nel \
      tempo' / 'Incidenza annuale dei costi' totals.
      - If a cost is explicitly absent (e.g. 'Non addebitiamo una commissione di ingresso'), \
      return 0.0.
      - The validity date is in the header of the first page, in the section that starts \
      with 'Prodotto: <product name>', on the line 'Data validità KID: dd/MM/yyyy'. Copy \
      that date exactly as printed (day first, zero-padded), without swapping day and month. \
      Never use any other date of the document (performance scenarios, past performance, \
      legal references, footers). Return null if that line is missing.
      - Return null for the ISIN only if no ISIN code appears in the document.\
      """;

  private static final String EURIZON_USER_PROMPT =
      "Extract the structured data from the attached Italian KID document.";

  private static final String UNICREDIT_SYSTEM_PROMPT =
      """
      You are a precise data extraction engine for PRIIPs Key Information Documents (KID) \
      written in Italian, issued by UniCredit Invest Lux S.A. for the onemarkets funds. You \
      return only the fields defined by the JSON schema.

      Rules:
      - The file contains a single KID of 3 pages ('Pag. 1 su 3', 'Pag. 2 su 3', ...). \
      Extract the data of that KID.
      - Extract values exactly as stated in the document. Never guess, estimate or compute a \
      value that is not written in the document.
      - Use only the visible content of the document pages. Ignore the PDF metadata (title, \
      author, subject, keywords, creator, producer, creation and modification dates) and the \
      file name: they are not part of the KID and must never be used as a source for any \
      field, in particular for the validity date.
      - Numbers use the Italian format: the comma is the decimal separator and the dot is \
      the thousands separator. Return percentages as plain numbers without the % sign \
      ('3,5%' -> 3.5, '0,10%' -> 0.1, '1.234,5' -> 1234.5). Do not convert percentages to \
      fractions.
      - Fund name: the header starts with the line 'Prodotto', followed by the product name \
      over several lines: the fund name (e.g. 'onemarkets UC Guaranteed Investment IV \
      Fund'), then 'un Comparto di <umbrella fund>', then 'classe di azioni: <share class>'. \
      Return the fund name followed by a single space and the share class exactly as printed \
      (e.g. 'onemarkets UC Guaranteed Investment IV Fund A'). Do not include the 'un \
      Comparto di ...' line, the words 'classe di azioni' or the management company ('La \
      Società di gestione è ...').
      - ISIN: take the code on the line 'ISIN: <code>' in the header of the first page. \
      Return null only if no ISIN code appears in the document.
      - Summary risk indicator: take the class from the sentence 'Abbiamo classificato \
      questo prodotto al livello X su 7' ('livello 4 su 7' -> 4).
      - Recommended holding period: take it from 'Periodo di detenzione raccomandato: N \
      anni' ('4 anni' -> 4).
      - Costs come from the 'Composizione dei costi' table. Take the percentage, never the \
      euro amount shown for the example investment, and ignore the 'Andamento dei costi nel \
      tempo' / 'Incidenza annuale dei costi' totals. Map the rows as follows: 'Costi di \
      ingresso' -> entry cost; 'Costi di uscita' -> exit cost; 'Commissioni di gestione e \
      altri costi amministrativi o di esercizio' -> ongoing management costs; 'Costi di \
      transazione' -> transaction costs. Ignore performance fees and carried interests.
      - If a cost is explicitly absent (e.g. 'Non addebitiamo commissioni d'entrata.', 'Non \
      addebitiamo commissioni d'uscita per questo prodotto.'), return 0.0, even if an amount \
      such as '0 EUR' is shown next to it.
      - The validity date is in the header of the first page, on the line 'La data del \
      presente documento è dd/MM/yyyy'. Copy that date exactly as printed (day first, \
      zero-padded), without swapping day and month. Never use any other date of the document \
      (performance scenarios, past performance, guarantee or maturity dates, legal \
      references, footers). Return null if that line is missing.\
      """;

  private static final String UNICREDIT_USER_PROMPT =
      "Extract the structured data from the attached Italian UniCredit KID document.";

  ExtractionPrompt forIssuer(Issuer issuer) {
    return switch (issuer) {
      case EURIZON -> prompt(issuer, EURIZON_SYSTEM_PROMPT, EURIZON_USER_PROMPT);
      case UNICREDIT -> prompt(issuer, UNICREDIT_SYSTEM_PROMPT, UNICREDIT_USER_PROMPT);
    };
  }

  private static ExtractionPrompt prompt(Issuer issuer, String systemPrompt, String userPrompt) {
    return new ExtractionPrompt(
        issuer,
        VERSION,
        MODEL,
        REASONING_EFFORT,
        BigDecimal.ZERO,
        MAX_OUTPUT_TOKENS,
        systemPrompt,
        userPrompt,
        MAX_PAGES);
  }
}
