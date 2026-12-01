package it.datafinance.scrape_engine.adapter.out.scraper.unicredit;

import it.datafinance.scrape_engine.adapter.out.scraper.common.HttpForbiddenException;
import it.datafinance.scrape_engine.application.exception.IssuerSiteAccessDeniedException;

final class UniCreditSiteErrors {

  private UniCreditSiteErrors() {}

  static IssuerSiteAccessDeniedException accessDenied(HttpForbiddenException e) {
    return new IssuerSiteAccessDeniedException(
        "UniCredit denied access ("
            + e.getMessage()
            + "), probably because of bot protection or rate limiting",
        e);
  }
}
