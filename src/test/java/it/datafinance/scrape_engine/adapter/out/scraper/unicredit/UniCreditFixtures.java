package it.datafinance.scrape_engine.adapter.out.scraper.unicredit;

/** Cut-down copies of the UniCredit responses. */
final class UniCreditFixtures {

  static final String QUICK_SEARCH =
      """
      {"quickSearchProductsResults":[
      {"id":499045702,"name":"onemarkets UC Guaranteed Investment IV Fund A","isin":"LU3059551591","wkn":"A417K3","currency":"EUR","bid":"101,57","ask":"-","changePer":"0,0196","quotetime":"26.11.2026 21:02","fund":true,"fundTitle":"Prezzo di riferimento"},
      {"id":499045703,"name":"onemarkets Global Equity Fund B","isin":"LU1111111118","wkn":"A000001","currency":"EUR","fund":true},
      {"id":499045704,"name":"onemarkets Duplicate Fund","isin":"LU3059551591","wkn":"A417K3","currency":"EUR","fund":true},
      {"id":499045705,"name":"Not a fund","isin":"LU2222222229","wkn":"A000002","currency":"EUR","fund":false},
      {"id":499045706,"name":"Fund without ISIN","isin":"","wkn":"A000003","currency":"EUR","fund":true}
      ],"quickSearchUnderlyingResults":[],"quickSearchSuggestionsResults":[]}
      """;

  static final String DOWNLOADS =
      """
      [{"title":"Prospetto","link":"/content/si-relaunch/it/it/productpage.pdf?document=Condizioni_Definitive_LU3059551591.pdf","fileType":"PDF","fileSize":6662319,"trackingAction":"HANDOUT"},
      {"title":"Key Information Document","link":"https://docs.data2report.lu/documents/UniCredit/docs/EU_PRIIP_KID_it_it_LU3059551591.pdf","fileType":"PDF","fileSize":0,"trackingAction":"KID"},
      {"title":"Report semestrale","link":"/content/si-relaunch/it/it/productpage.pdf?document=Report_LU3059551591.pdf","fileType":"PDF","fileSize":100,"trackingAction":"MID_YEAR_REVIEW"}]
      """;

  static final String DOWNLOADS_RELATIVE_KID =
      """
      [{"title":"Key Information Document","link":"/content/si-relaunch/it/it/productpage.pdf?document=KID_LU3059551591.pdf","fileType":"PDF","fileSize":0,"trackingAction":"KID"}]
      """;

  static final String DOWNLOADS_WITHOUT_KID =
      """
      [{"title":"Prospetto","link":"/content/si-relaunch/it/it/productpage.pdf?document=Condizioni_Definitive_LU3059551591.pdf","fileType":"PDF","fileSize":6662319,"trackingAction":"HANDOUT"}]
      """;

  static final String AKAMAI_HTML =
      "<HTML><HEAD><TITLE>Access Denied</TITLE></HEAD><BODY>Access Denied</BODY></HTML>";

  private UniCreditFixtures() {}
}
