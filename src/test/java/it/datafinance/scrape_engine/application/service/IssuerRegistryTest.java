package it.datafinance.scrape_engine.application.service;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import it.datafinance.scrape_engine.application.exception.IssuerNotSupportedException;
import it.datafinance.scrape_engine.application.port.out.IssuerSpecific;
import it.datafinance.scrape_engine.domain.model.Issuer;
import java.util.List;
import org.junit.jupiter.api.Test;

class IssuerRegistryTest {

  private static final IssuerSpecific UNICREDIT = () -> Issuer.UNICREDIT;

  @Test
  void should_failToStart_when_twoItemsServeTheSameIssuer() {
    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> new IssuerRegistry<>(List.of(UNICREDIT, UNICREDIT), "thing"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Two thing registered for UNICREDIT"));
  }

  @Test
  void should_throwIssuerNotSupported_when_issuerHasNoItem() {
    IssuerRegistry<IssuerSpecific> registry = new IssuerRegistry<>(List.of(UNICREDIT), "thing");

    assertSoftly(softly ->
        softly
            .assertThatThrownBy(() -> registry.require(Issuer.EURIZON))
            .isInstanceOf(IssuerNotSupportedException.class)
            .hasMessage("No thing registered for EURIZON"));
  }

  @Test
  void should_findItem_when_registered() {
    IssuerRegistry<IssuerSpecific> registry = new IssuerRegistry<>(List.of(UNICREDIT), "thing");

    assertSoftly(softly -> {
      softly.assertThat(registry.find(Issuer.UNICREDIT)).containsSame(UNICREDIT);
      softly.assertThat(registry.find(Issuer.EURIZON)).isEmpty();
    });
  }
}
