package it.datafinance.scrape_engine.adapter.out.scraper.unicredit;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import it.datafinance.scrape_engine.adapter.out.scraper.common.HttpForbiddenException;
import it.datafinance.scrape_engine.adapter.out.scraper.common.ScraperHttpClient;
import it.datafinance.scrape_engine.application.exception.IssuerSiteAccessDeniedException;
import it.datafinance.scrape_engine.application.exception.IssuerSiteUnavailableException;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.Product;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class UniCreditProductListProviderTest {

  private static final URI LIST_URL = URI.create("https://www.invest.unicredit.lu/quicksearch?x=1");

  private final ScraperHttpClient client = mock(ScraperHttpClient.class);
  private final UniCreditProductListProvider provider =
      new UniCreditProductListProvider(
          client,
          new UniCreditResponseReader(JsonMapper.builder().build()),
          new UniCreditScraperProperties(
              LIST_URL,
              "https://docs.data2report.lu/documents/UniCredit/docs/EU_PRIIP_KID_it_it_{isin}.pdf",
              "https://www.invest.unicredit.lu/bin/downloads.json?productId={productId}",
              "https://www.invest.unicredit.lu/it/it.html",
              Duration.ZERO,
              "test-agent"));

  @Test
  void should_listDistinctFundsWithKidUrlBuiltFromIsin_when_quickSearchListsProducts()
      throws Exception {
    when(client.fetchText(LIST_URL)).thenReturn(UniCreditFixtures.QUICK_SEARCH);

    List<Product> products = provider.listProducts();

    assertSoftly(softly -> {
      softly.assertThat(provider.issuer()).isEqualTo(Issuer.UNICREDIT);
      softly.assertThat(products).hasSize(2);
      softly
          .assertThat(products.getFirst())
          .isEqualTo(
              new Product(
                  Issuer.UNICREDIT,
                  "LU3059551591",
                  "onemarkets UC Guaranteed Investment IV Fund A",
                  URI.create(
                      "https://docs.data2report.lu/documents/UniCredit/docs/EU_PRIIP_KID_it_it_LU3059551591.pdf"),
                  "499045702"));
      softly.assertThat(products.get(1).isin()).isEqualTo("LU1111111118");
    });
  }

  @Test
  void should_throwAccessDenied_when_quickSearchIsForbidden() throws Exception {
    when(client.fetchText(LIST_URL)).thenThrow(new HttpForbiddenException(LIST_URL));

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(provider::listProducts)
            .isInstanceOf(IssuerSiteAccessDeniedException.class));
  }

  @Test
  void should_throwUnavailable_when_quickSearchReturnsHtml() throws Exception {
    when(client.fetchText(LIST_URL)).thenReturn(UniCreditFixtures.AKAMAI_HTML);

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(provider::listProducts)
            .isInstanceOf(IssuerSiteUnavailableException.class));
  }

  @Test
  void should_dropRowsWithMissingFields_when_quickSearchHasIncompleteProducts() throws Exception {
    when(client.fetchText(LIST_URL))
        .thenReturn(
            """
            {"quickSearchProductsResults":[
            {"isin":"LU9999999990","fund":true},
            {"id":1,"name":"No fund flag","isin":"LU1111111118"},
            {"id":499045702,"name":"Fund A","isin":"LU3059551591","fund":true}]}
            """);

    List<Product> products = provider.listProducts();

    assertSoftly(softly ->
        softly.assertThat(products).extracting(Product::isin).containsExactly("LU3059551591"));
  }
}
