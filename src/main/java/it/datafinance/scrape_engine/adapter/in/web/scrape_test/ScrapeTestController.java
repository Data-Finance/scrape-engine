package it.datafinance.scrape_engine.adapter.in.web.scrape_test;

import it.datafinance.scrape_engine.adapter.in.web.scrape_test.dto.ScrapeTestResponseDto;
import it.datafinance.scrape_engine.adapter.in.web.scrape_test.dto.ScrapedProductDto;
import it.datafinance.scrape_engine.application.port.in.ScrapeKidsUseCase;
import it.datafinance.scrape_engine.application.port.in.ScrapeResult;
import it.datafinance.scrape_engine.application.port.in.ScrapedProductSummary;
import it.datafinance.scrape_engine.domain.model.Issuer;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Temporary endpoint to try a scrape by hand. It needs no authentication, so it only exists when
 * {@code scraper.test-api.enabled=true}. It runs the scrape use case directly: replace it with a
 * proper trigger, such as a batch job, once the scrape flow is scheduled.
 */
@RestController
@RequestMapping("/scrape-test")
@ConditionalOnProperty(name = "scraper.test-api.enabled", havingValue = "true")
class ScrapeTestController {

  private final ScrapeKidsUseCase scrapeKids;

  ScrapeTestController(ScrapeKidsUseCase scrapeKids) {
    this.scrapeKids = scrapeKids;
  }

  /**
   * Runs the scrape synchronously: the response arrives only when every file is downloaded. The
   * corporation is the name of the issuer, in any case.
   */
  @GetMapping("/{corporation}")
  ResponseEntity<ScrapeTestResponseDto> scrape(
      @PathVariable String corporation, @RequestParam(required = false) @Nullable URI url) {
    Optional<Issuer> issuer = issuerOf(corporation);
    if (issuer.isEmpty()) {
      return ResponseEntity.status(HttpStatus.NOT_FOUND)
          .body(
              new ScrapeTestResponseDto(
                  false,
                  "PARSER.NOT_FOUND",
                  "No scraper for corporation " + corporation,
                  0,
                  List.of()));
    }
    return switch (scrapeKids.scrape(issuer.get(), url)) {
      case ScrapeResult.Success success -> {
        List<ScrapedProductDto> products = success.products().stream().map(this::toDto).toList();
        yield ResponseEntity.ok(
            new ScrapeTestResponseDto(true, null, null, products.size(), products));
      }
      case ScrapeResult.Failed failed ->
          ResponseEntity.status(HttpStatus.BAD_GATEWAY)
              .body(
                  new ScrapeTestResponseDto(false, failed.code(), failed.message(), 0, List.of()));
    };
  }

  private Optional<Issuer> issuerOf(String slug) {
    return Arrays.stream(Issuer.values())
        .filter(issuer -> issuer.name().equalsIgnoreCase(slug))
        .findFirst();
  }

  private ScrapedProductDto toDto(ScrapedProductSummary product) {
    return new ScrapedProductDto(
        product.productName(), product.isin(), product.fileName(), product.sizeBytes());
  }
}
