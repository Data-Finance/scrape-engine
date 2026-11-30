package it.datafinance.scrape_engine.adapter.in.web.scrape_test;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.datafinance.scrape_engine.application.port.in.ScrapeKidsUseCase;
import it.datafinance.scrape_engine.application.port.in.ScrapeResult;
import it.datafinance.scrape_engine.application.port.in.ScrapedProductSummary;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.support.TestRsaKeys;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
    properties = {"scraper.test-api.enabled=true", "kid-extraction.prompts.seed-on-startup=false"})
@AutoConfigureMockMvc
@Execution(ExecutionMode.SAME_THREAD)
class ScrapeTestControllerIntegrationTest {

  private static final String SITE_URL = "https://example.com/documents";
  private static final URI SITE_URI = URI.create(SITE_URL);

  @DynamicPropertySource
  static void rsaKeys(DynamicPropertyRegistry registry) {
    TestRsaKeys.register(registry);
  }

  @Autowired MockMvc mvc;
  @MockitoBean ScrapeKidsUseCase scrapeKids;

  @Test
  void should_returnScrapedProductsWithoutAuthentication_when_scrapeSucceeds() throws Exception {
    given(scrapeKids.scrape(Issuer.EURIZON, SITE_URI))
        .willReturn(
            new ScrapeResult.Success(
                List.of(
                    new ScrapedProductSummary(
                        "Fund A", "IT0005506610", "55_1_IT0005506610.pdf", 3))));

    mvc.perform(get("/scrape-test/eurizon").param("url", SITE_URL))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.productCount").value(1))
        .andExpect(jsonPath("$.products[0].productName").value("Fund A"))
        .andExpect(jsonPath("$.products[0].isin").value("IT0005506610"))
        .andExpect(jsonPath("$.products[0].fileName").value("55_1_IT0005506610.pdf"))
        .andExpect(jsonPath("$.products[0].sizeBytes").value(3))
        .andExpect(jsonPath("$.products[0].data").doesNotExist());
  }

  @Test
  void should_returnBadGatewayWithErrorCode_when_scrapeFails() throws Exception {
    given(scrapeKids.scrape(Issuer.EURIZON, SITE_URI))
        .willReturn(new ScrapeResult.Failed("Eurizon denied access", "EURIZON.ACCESS_DENIED"));

    mvc.perform(get("/scrape-test/eurizon").param("url", SITE_URL))
        .andExpect(status().isBadGateway())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("EURIZON.ACCESS_DENIED"))
        .andExpect(jsonPath("$.errorMessage").value("Eurizon denied access"))
        .andExpect(jsonPath("$.productCount").value(0));
  }

  @Test
  void should_scrapeConfiguredUrl_when_urlIsMissing() throws Exception {
    given(scrapeKids.scrape(Issuer.EURIZON, null)).willReturn(new ScrapeResult.Success(List.of()));

    mvc.perform(get("/scrape-test/eurizon")).andExpect(status().isOk());

    assertSoftly(softly ->
        softly
            .assertThatCode(() -> verify(scrapeKids).scrape(Issuer.EURIZON, null))
            .doesNotThrowAnyException());
  }

  @Test
  void should_mapUnicreditSlugToIssuer_when_pathIsUnicredit() throws Exception {
    given(scrapeKids.scrape(Issuer.UNICREDIT, null))
        .willReturn(new ScrapeResult.Success(List.of()));

    mvc.perform(get("/scrape-test/unicredit")).andExpect(status().isOk());

    assertSoftly(softly ->
        softly
            .assertThatCode(() -> verify(scrapeKids).scrape(Issuer.UNICREDIT, null))
            .doesNotThrowAnyException());
  }

  @Test
  void should_returnNotFoundWithParserNotFound_when_corporationIsUnknown() throws Exception {
    mvc.perform(get("/scrape-test/acme"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("PARSER.NOT_FOUND"))
        .andExpect(jsonPath("$.errorMessage").value("No scraper for corporation acme"));

    assertSoftly(softly ->
        softly.assertThatCode(() -> verifyNoInteractions(scrapeKids)).doesNotThrowAnyException());
  }
}
