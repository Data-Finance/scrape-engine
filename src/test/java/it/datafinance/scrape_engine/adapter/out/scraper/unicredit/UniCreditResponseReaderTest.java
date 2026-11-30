package it.datafinance.scrape_engine.adapter.out.scraper.unicredit;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import it.datafinance.scrape_engine.adapter.out.scraper.unicredit.dto.UniCreditProductDto;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class UniCreditResponseReaderTest {

  private final UniCreditResponseReader reader =
      new UniCreditResponseReader(JsonMapper.builder().build());

  @Test
  void should_readProducts_when_quickSearchReturnsThem() throws IOException {
    List<UniCreditProductDto> products = reader.readProducts(UniCreditFixtures.QUICK_SEARCH);

    assertSoftly(softly -> {
      softly.assertThat(products).hasSize(5);
      softly
          .assertThat(products.getFirst())
          .isEqualTo(
              new UniCreditProductDto(
                  499045702L,
                  "onemarkets UC Guaranteed Investment IV Fund A",
                  "LU3059551591",
                  true));
    });
  }

  @Test
  void should_returnNoProducts_when_arrayIsMissing() throws IOException {
    List<UniCreditProductDto> products = reader.readProducts("{}");

    assertSoftly(softly -> softly.assertThat(products).isEmpty());
  }

  @Test
  void should_returnNoProducts_when_rootIsNull() throws IOException {
    List<UniCreditProductDto> products = reader.readProducts("null");

    assertSoftly(softly -> softly.assertThat(products).isEmpty());
  }

  @Test
  void should_throwIOException_when_quickSearchIsNotJson() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> reader.readProducts(UniCreditFixtures.AKAMAI_HTML))
            .isInstanceOf(IOException.class)
            .hasMessageContaining("did not return JSON"));
  }

  @Test
  void should_readKidLink_when_downloadsListAKid() throws IOException {
    Optional<String> absolute = reader.readKidLink(UniCreditFixtures.DOWNLOADS);
    Optional<String> relative = reader.readKidLink(UniCreditFixtures.DOWNLOADS_RELATIVE_KID);

    assertSoftly(softly -> {
      softly
          .assertThat(absolute)
          .contains(
              "https://docs.data2report.lu/documents/UniCredit/docs/EU_PRIIP_KID_it_it_LU3059551591.pdf");
      softly
          .assertThat(relative)
          .contains("/content/si-relaunch/it/it/productpage.pdf?document=KID_LU3059551591.pdf");
    });
  }

  @Test
  void should_returnNoLink_when_downloadsListNoKid() throws IOException {
    Optional<String> link = reader.readKidLink(UniCreditFixtures.DOWNLOADS_WITHOUT_KID);

    assertSoftly(softly -> softly.assertThat(link).isEmpty());
  }
}
