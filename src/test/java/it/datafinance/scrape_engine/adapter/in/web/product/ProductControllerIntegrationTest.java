package it.datafinance.scrape_engine.adapter.in.web.product;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.datafinance.scrape_engine.application.exception.IssuerNotSupportedException;
import it.datafinance.scrape_engine.application.exception.ScrapeQueueFullException;
import it.datafinance.scrape_engine.application.port.in.FindProductUseCase;
import it.datafinance.scrape_engine.application.port.in.RejectedProduct;
import it.datafinance.scrape_engine.application.port.in.RejectionReason;
import it.datafinance.scrape_engine.application.port.in.ScrapeProductsUseCase;
import it.datafinance.scrape_engine.application.port.in.ScrapeSubmission;
import it.datafinance.scrape_engine.application.port.in.SyncProductsUseCase;
import it.datafinance.scrape_engine.domain.model.CatalogProduct;
import it.datafinance.scrape_engine.domain.model.Issuer;
import it.datafinance.scrape_engine.domain.model.Product;
import it.datafinance.scrape_engine.domain.model.ProductScrape;
import it.datafinance.scrape_engine.domain.model.ProductScrapeStatus;
import it.datafinance.scrape_engine.support.TestRsaKeys;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest(properties = "products.change-stream.enabled=false")
@AutoConfigureMockMvc
@Execution(ExecutionMode.SAME_THREAD)
class ProductControllerIntegrationTest {

  private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");
  private static final String ISIN = "LU3059551591";

  @DynamicPropertySource
  static void rsaKeys(DynamicPropertyRegistry registry) {
    TestRsaKeys.register(registry);
  }

  @Autowired MockMvc mvc;
  @MockitoBean SyncProductsUseCase sync;
  @MockitoBean ScrapeProductsUseCase scrape;
  @MockitoBean FindProductUseCase find;

  private static RequestPostProcessor admin() {
    return jwt().authorities(new SimpleGrantedAuthority("SCOPE_ROLE_ADMIN"));
  }

  private static RequestPostProcessor user() {
    return jwt().authorities(new SimpleGrantedAuthority("SCOPE_ROLE_USER"));
  }

  @Test
  void should_return202WithRunId_when_syncIsSubmittedByAdmin() throws Exception {
    given(sync.submit(Issuer.UNICREDIT)).willReturn("run1");

    mvc.perform(post("/products/unicredit/sync").with(admin()))
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.runId").value("run1"));
  }

  @Test
  void should_return403_when_userIsNotAdmin() throws Exception {
    mvc.perform(post("/products/unicredit/sync").with(user())).andExpect(status().isForbidden());
  }

  @Test
  void should_return401_when_unauthenticated() throws Exception {
    mvc.perform(post("/products/unicredit/sync").with(csrf())).andExpect(status().isUnauthorized());
  }

  @Test
  void should_return404IssuerNotFound_when_issuerIsUnknown() throws Exception {
    mvc.perform(post("/products/acme/sync").with(admin()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("ISSUER.NOT_FOUND"));
  }

  @Test
  void should_return404IssuerNotSupported_when_issuerHasNoProvider() throws Exception {
    given(sync.submit(Issuer.EURIZON))
        .willThrow(new IssuerNotSupportedException(Issuer.EURIZON, "product list provider"));

    mvc.perform(post("/products/EURIZON/sync").with(admin()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("ISSUER.NOT_SUPPORTED"));
  }

  @Test
  void should_return202WithAcceptedAndRejected_when_someIsinsAreAccepted() throws Exception {
    given(scrape.submit(Issuer.UNICREDIT, List.of(ISIN, "bad")))
        .willReturn(
            new ScrapeSubmission(
                "run2",
                List.of(ISIN),
                List.of(new RejectedProduct("bad", RejectionReason.INVALID_ISIN))));

    mvc.perform(
            post("/products/unicredit/scrape")
                .with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"isins\":[\"" + ISIN + "\",\"bad\"]}"))
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.runId").value("run2"))
        .andExpect(jsonPath("$.accepted[0]").value(ISIN))
        .andExpect(jsonPath("$.rejected[0].reason").value("INVALID_ISIN"));
  }

  @Test
  void should_return422_when_noIsinIsAccepted() throws Exception {
    given(scrape.submit(any(), any()))
        .willReturn(
            new ScrapeSubmission(
                null,
                List.of(),
                List.of(new RejectedProduct(ISIN, RejectionReason.UNKNOWN_PRODUCT))));

    mvc.perform(
            post("/products/unicredit/scrape")
                .with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"isins\":[\"" + ISIN + "\"]}"))
        .andExpect(status().is(422))
        .andExpect(jsonPath("$.runId").doesNotExist())
        .andExpect(jsonPath("$.rejected[0].reason").value("UNKNOWN_PRODUCT"));
  }

  @Test
  void should_return400_when_isinListIsEmpty() throws Exception {
    mvc.perform(
            post("/products/unicredit/scrape")
                .with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"isins\":[]}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("REQUEST.INVALID"));
  }

  @Test
  void should_return503_when_queueIsFull() throws Exception {
    willThrow(new ScrapeQueueFullException("full")).given(sync).submit(Issuer.UNICREDIT);

    mvc.perform(post("/products/unicredit/sync").with(admin()))
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.code").value("SCRAPE.QUEUE_FULL"));
  }

  @Test
  void should_returnProduct_when_found() throws Exception {
    Product product =
        new Product(Issuer.UNICREDIT, ISIN, "Fund", URI.create("https://k/a.pdf"), "42");
    given(find.find(Issuer.UNICREDIT, ISIN))
        .willReturn(
            Optional.of(
                new CatalogProduct(
                    product,
                    true,
                    NOW,
                    NOW,
                    "run0",
                    new ProductScrape("run2", ProductScrapeStatus.SUCCESS, null, "ex1", NOW),
                    NOW)));

    mvc.perform(get("/products/unicredit/" + ISIN).with(user()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.isin").value(ISIN))
        .andExpect(jsonPath("$.active").value(true))
        .andExpect(jsonPath("$.lastScrape.status").value("SUCCESS"))
        .andExpect(jsonPath("$.lastScrape.runId").value("run2"));
  }

  @Test
  void should_return404_when_productIsUnknown() throws Exception {
    given(find.find(Issuer.UNICREDIT, ISIN)).willReturn(Optional.empty());

    mvc.perform(get("/products/unicredit/" + ISIN).with(user()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("PRODUCT.NOT_FOUND"));
  }

  @Test
  void should_return400_when_bodyIsMalformed() throws Exception {
    mvc.perform(
            post("/products/unicredit/scrape")
                .with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{not json"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("REQUEST.INVALID"));
  }

  @Test
  void should_return400_when_bodyIsMissing() throws Exception {
    mvc.perform(
            post("/products/unicredit/scrape")
                .with(admin())
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("REQUEST.INVALID"));
  }

  @Test
  void should_return400_when_moreThan100IsinsAreSent() throws Exception {
    String isins =
        IntStream.range(0, 101).mapToObj(i -> "\"" + ISIN + "\"").collect(Collectors.joining(","));

    mvc.perform(
            post("/products/unicredit/scrape")
                .with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"isins\":[" + isins + "]}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("REQUEST.INVALID"));
  }

  @Test
  void should_return400_when_anIsinIsBlank() throws Exception {
    mvc.perform(
            post("/products/unicredit/scrape")
                .with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"isins\":[\" \"]}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("REQUEST.INVALID"));
  }

  @Test
  void should_return403_when_userScrapes() throws Exception {
    mvc.perform(
            post("/products/unicredit/scrape")
                .with(user())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"isins\":[\"" + ISIN + "\"]}"))
        .andExpect(status().isForbidden());
  }

  @Test
  void should_returnProduct_when_isinIsLowercase() throws Exception {
    Product product =
        new Product(Issuer.UNICREDIT, ISIN, "Fund", URI.create("https://k/a.pdf"), null);
    given(find.find(Issuer.UNICREDIT, ISIN.toLowerCase(Locale.ROOT)))
        .willReturn(Optional.of(new CatalogProduct(product, true, NOW, NOW, "run0", null, NOW)));

    mvc.perform(get("/products/unicredit/" + ISIN.toLowerCase(Locale.ROOT)).with(user()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.isin").value(ISIN));
  }
}
