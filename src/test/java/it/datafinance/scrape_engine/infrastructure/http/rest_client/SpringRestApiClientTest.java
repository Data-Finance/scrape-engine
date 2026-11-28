package it.datafinance.scrape_engine.infrastructure.http.rest_client;

import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import it.datafinance.scrape_engine.infrastructure.http.RestApiException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class SpringRestApiClientTest {

  private static final URI FUNDS = URI.create("http://api.test/funds");

  record FundDto(String isin, String name) {}

  private MockRestServiceServer server;
  private SpringRestApiClient client;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder();
    server = MockRestServiceServer.bindTo(builder).build();
    client = new SpringRestApiClient(builder.build());
  }

  @Test
  void should_deserializeBody_when_getSucceeds() {
    server
        .expect(requestTo(FUNDS))
        .andExpect(method(HttpMethod.GET))
        .andExpect(header("Authorization", "Bearer token"))
        .andRespond(
            withSuccess(
                "{\"isin\":\"IT0005506610\",\"name\":\"Fund\"}", MediaType.APPLICATION_JSON));

    FundDto fund = client.get(FUNDS, Map.of("Authorization", "Bearer token"), FundDto.class);

    assertSoftly(softly -> softly.assertThat(fund).isEqualTo(new FundDto("IT0005506610", "Fund")));
    server.verify();
  }

  @Test
  void should_deserializeGenericList_when_getWithTypeReference() {
    server
        .expect(requestTo(FUNDS))
        .andRespond(withSuccess("[{\"isin\":\"A\",\"name\":\"a\"}]", MediaType.APPLICATION_JSON));

    List<FundDto> funds = client.get(FUNDS, new ParameterizedTypeReference<List<FundDto>>() {});

    assertSoftly(softly -> softly.assertThat(funds).containsExactly(new FundDto("A", "a")));
  }

  @Test
  void should_sendJsonBody_when_post() {
    server
        .expect(requestTo(FUNDS))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().contentType(MediaType.APPLICATION_JSON))
        .andExpect(content().json("{\"isin\":\"A\",\"name\":\"a\"}"))
        .andRespond(withSuccess("{\"isin\":\"A\",\"name\":\"a\"}", MediaType.APPLICATION_JSON));

    FundDto created = client.post(FUNDS, new FundDto("A", "a"), FundDto.class);

    assertSoftly(softly -> softly.assertThat(created).isEqualTo(new FundDto("A", "a")));
    server.verify();
  }

  @Test
  void should_sendJsonBody_when_put() {
    server
        .expect(requestTo(FUNDS))
        .andExpect(method(HttpMethod.PUT))
        .andExpect(content().json("{\"isin\":\"A\",\"name\":\"b\"}"))
        .andRespond(withSuccess("{\"isin\":\"A\",\"name\":\"b\"}", MediaType.APPLICATION_JSON));

    FundDto updated = client.put(FUNDS, new FundDto("A", "b"), FundDto.class);

    assertSoftly(softly -> softly.assertThat(updated).isEqualTo(new FundDto("A", "b")));
    server.verify();
  }

  @Test
  void should_complete_when_deleteReturnsNoContent() {
    server
        .expect(requestTo(FUNDS))
        .andExpect(method(HttpMethod.DELETE))
        .andRespond(withNoContent());

    client.delete(FUNDS);

    server.verify();
  }

  @Test
  void should_throwWithStatusAndBody_when_serverAnswersWithError() {
    server
        .expect(requestTo(FUNDS))
        .andRespond(withResourceNotFound().body("not here").contentType(MediaType.TEXT_PLAIN));

    RestApiException e =
        catchThrowableOfType(RestApiException.class, () -> client.get(FUNDS, FundDto.class));

    assertSoftly(softly -> {
      softly.assertThat(e.statusCode()).isEqualTo(404);
      softly.assertThat(e.responseBody()).isEqualTo("not here");
    });
  }

  @Test
  void should_throwWithStatus_when_serverFails() {
    server.expect(requestTo(FUNDS)).andRespond(withServerError());

    RestApiException e =
        catchThrowableOfType(RestApiException.class, () -> client.get(FUNDS, FundDto.class));

    assertSoftly(softly -> softly.assertThat(e.statusCode()).isEqualTo(500));
  }

  @Test
  void should_throw_when_bodyIsEmpty() {
    server.expect(requestTo(FUNDS)).andRespond(withNoContent());

    RestApiException e =
        catchThrowableOfType(RestApiException.class, () -> client.get(FUNDS, FundDto.class));

    assertSoftly(softly -> {
      softly.assertThat(e).hasMessageContaining("empty body");
      softly.assertThat(e.statusCode()).isNull();
    });
  }

  @Test
  void should_wrapException_when_responseIsNotValidJson() {
    server.expect(requestTo(FUNDS)).andRespond(withSuccess("not json", MediaType.APPLICATION_JSON));

    RestApiException e =
        catchThrowableOfType(RestApiException.class, () -> client.get(FUNDS, FundDto.class));

    assertSoftly(softly -> softly.assertThat(e).hasCauseInstanceOf(Exception.class));
  }
}
