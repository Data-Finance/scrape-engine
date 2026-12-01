package it.datafinance.scrape_engine.adapter.out.scraper.unicredit;

import it.datafinance.scrape_engine.adapter.out.scraper.common.HttpForbiddenException;
import it.datafinance.scrape_engine.adapter.out.scraper.common.ScraperHttpClient;
import it.datafinance.scrape_engine.adapter.out.scraper.unicredit.dto.UniCreditProductDto;
import it.datafinance.scrape_engine.application.exception.IssuerSiteUnavailableException;
import it.datafinance.scrape_engine.application.port.out.ProductListProvider;
import it.datafinance.scrape_engine.domain.model.Isin;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.Product;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The UniCredit (onemarkets) funds. The quick search lists every fund with its ISIN, and the KID is
 * at a URL built from the ISIN.
 */
class UniCreditProductListProvider implements ProductListProvider {

  private static final Logger log = LoggerFactory.getLogger(UniCreditProductListProvider.class);

  private final ScraperHttpClient client;
  private final UniCreditResponseReader reader;
  private final UniCreditScraperProperties properties;

  UniCreditProductListProvider(
      ScraperHttpClient client,
      UniCreditResponseReader reader,
      UniCreditScraperProperties properties) {
    this.client = client;
    this.reader = reader;
    this.properties = properties;
  }

  @Override
  public Issuer issuer() {
    return Issuer.UNICREDIT;
  }

  @Override
  public List<Product> listProducts() throws InterruptedException {
    try {
      List<UniCreditProductDto> listed =
          reader.readProducts(client.fetchText(properties.listUrl()));
      List<Product> products = distinctFunds(listed);
      log.info(
          "UniCredit quick search lists {} products, {} distinct funds with a valid ISIN",
          listed.size(),
          products.size());
      return products;
    } catch (HttpForbiddenException e) {
      throw UniCreditSiteErrors.accessDenied(e);
    } catch (IOException e) {
      throw new IssuerSiteUnavailableException("Impossible to fetch the UniCredit fund list", e);
    }
  }

  private List<Product> distinctFunds(List<UniCreditProductDto> listed) {
    Set<String> seen = new HashSet<>();
    List<Product> products = new ArrayList<>();
    for (UniCreditProductDto product : listed) {
      String name = product.name();
      Long id = product.id();
      String isin = product.isin();
      if (name == null || name.isBlank() || id == null || product.fund() == null) {
        log.debug("UniCredit product {} dropped: it has no id, name or fund flag", product);
      } else if (!product.fund()) {
        log.debug("UniCredit product {} dropped: not a fund", name);
      } else if (isin == null || !Isin.isValid(isin)) {
        log.debug("UniCredit product {} dropped: no valid ISIN ({})", name, isin);
      } else if (!seen.add(isin)) {
        log.debug("UniCredit product {} dropped: duplicate ISIN {}", name, isin);
      } else {
        products.add(
            new Product(Issuer.UNICREDIT, isin, name, properties.kidUrl(isin), String.valueOf(id)));
      }
    }
    return products;
  }
}
