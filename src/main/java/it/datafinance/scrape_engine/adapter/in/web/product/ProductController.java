package it.datafinance.scrape_engine.adapter.in.web.product;

import it.datafinance.scrape_engine.adapter.in.web.exception.ProductNotFoundException;
import it.datafinance.scrape_engine.adapter.in.web.exception.UnknownIssuerException;
import it.datafinance.scrape_engine.adapter.in.web.product.dto.ProductDto;
import it.datafinance.scrape_engine.adapter.in.web.product.dto.ScrapeProductsRequestDto;
import it.datafinance.scrape_engine.adapter.in.web.product.dto.ScrapeSubmissionResponseDto;
import it.datafinance.scrape_engine.adapter.in.web.product.dto.SyncSubmissionResponseDto;
import it.datafinance.scrape_engine.adapter.in.web.product.mapper.ProductDtoMapper;
import it.datafinance.scrape_engine.application.port.in.FindProductUseCase;
import it.datafinance.scrape_engine.application.port.in.ScrapeProductsUseCase;
import it.datafinance.scrape_engine.application.port.in.ScrapeSubmission;
import it.datafinance.scrape_engine.application.port.in.SyncProductsUseCase;
import it.datafinance.scrape_engine.domain.model.Issuer;
import jakarta.validation.Valid;
import java.util.Arrays;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Sync and scrape runs are asynchronous: they answer 202 with a run id, and a product's {@code
 * lastScrape.runId} tells when the run reached it. The issuer in the path is the name of the
 * issuer, in any case.
 */
@RestController
@RequestMapping("/products")
class ProductController {

  private static final HttpStatusCode UNPROCESSABLE = HttpStatusCode.valueOf(422);

  private final SyncProductsUseCase syncProducts;
  private final ScrapeProductsUseCase scrapeProducts;
  private final FindProductUseCase findProduct;
  private final ProductDtoMapper mapper;

  ProductController(
      SyncProductsUseCase syncProducts,
      ScrapeProductsUseCase scrapeProducts,
      FindProductUseCase findProduct,
      ProductDtoMapper mapper) {
    this.syncProducts = syncProducts;
    this.scrapeProducts = scrapeProducts;
    this.findProduct = findProduct;
    this.mapper = mapper;
  }

  @PostMapping("/{issuer}/sync")
  ResponseEntity<SyncSubmissionResponseDto> sync(@PathVariable String issuer) {
    String runId = syncProducts.submit(issuerOf(issuer));
    return ResponseEntity.status(HttpStatus.ACCEPTED).body(new SyncSubmissionResponseDto(runId));
  }

  /** 202 when at least one ISIN is accepted, 422 with the reasons when none is. */
  @PostMapping("/{issuer}/scrape")
  ResponseEntity<ScrapeSubmissionResponseDto> scrape(
      @PathVariable String issuer, @Valid @RequestBody ScrapeProductsRequestDto request) {
    ScrapeSubmission submission = scrapeProducts.submit(issuerOf(issuer), request.isins());
    return ResponseEntity.status(submission.runId() == null ? UNPROCESSABLE : HttpStatus.ACCEPTED)
        .body(mapper.toDto(submission));
  }

  @GetMapping("/{issuer}/{isin}")
  ProductDto product(@PathVariable String issuer, @PathVariable String isin) {
    return findProduct
        .find(issuerOf(issuer), isin)
        .map(mapper::toDto)
        .orElseThrow(() -> new ProductNotFoundException(isin));
  }

  private static Issuer issuerOf(String slug) {
    return Arrays.stream(Issuer.values())
        .filter(issuer -> issuer.name().equalsIgnoreCase(slug))
        .findFirst()
        .orElseThrow(() -> new UnknownIssuerException(slug));
  }
}
