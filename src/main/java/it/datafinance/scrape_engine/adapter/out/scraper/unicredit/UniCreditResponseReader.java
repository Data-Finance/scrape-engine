package it.datafinance.scrape_engine.adapter.out.scraper.unicredit;

import it.datafinance.scrape_engine.adapter.out.scraper.unicredit.dto.UniCreditDownloadDto;
import it.datafinance.scrape_engine.adapter.out.scraper.unicredit.dto.UniCreditProductDto;
import it.datafinance.scrape_engine.adapter.out.scraper.unicredit.dto.UniCreditQuickSearchResponseDto;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Reads the JSON endpoints of the UniCredit site. */
class UniCreditResponseReader {

  private static final String KID_TRACKING_ACTION = "KID";
  private static final int ERROR_EXCERPT_LENGTH = 200;

  private final JsonMapper jsonMapper;

  UniCreditResponseReader(JsonMapper jsonMapper) {
    this.jsonMapper = jsonMapper;
  }

  /** The products of the quick search. Anything but JSON is an {@link IOException}. */
  List<UniCreditProductDto> readProducts(String json) throws IOException {
    try {
      UniCreditQuickSearchResponseDto response =
          jsonMapper.readValue(json, UniCreditQuickSearchResponseDto.class);
      List<UniCreditProductDto> products =
          response == null ? null : response.quickSearchProductsResults();
      return products == null ? List.of() : products;
    } catch (JacksonException e) {
      throw new IOException("UniCredit quick search did not return JSON: " + excerpt(json), e);
    }
  }

  /** The link of the KID among the downloads of a product, if it has one. */
  Optional<String> readKidLink(String json) throws IOException {
    try {
      List<UniCreditDownloadDto> downloads =
          jsonMapper.readerForListOf(UniCreditDownloadDto.class).readValue(json);
      return downloads.stream()
          .filter(download -> KID_TRACKING_ACTION.equalsIgnoreCase(download.trackingAction()))
          .map(UniCreditDownloadDto::link)
          .filter(link -> link != null && !link.isBlank())
          .findFirst();
    } catch (JacksonException e) {
      throw new IOException("UniCredit downloads did not return JSON: " + excerpt(json), e);
    }
  }

  private static String excerpt(String text) {
    return text.length() <= ERROR_EXCERPT_LENGTH ? text : text.substring(0, ERROR_EXCERPT_LENGTH);
  }
}
