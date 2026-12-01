package it.datafinance.scrape_engine.application.service;

import it.datafinance.scrape_engine.application.exception.IssuerNotSupportedException;
import it.datafinance.scrape_engine.application.port.out.IssuerSpecific;
import it.datafinance.scrape_engine.domain.model.Issuer;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The implementations of one kind, by the issuer they serve. */
final class IssuerRegistry<T extends IssuerSpecific> {

  private final Map<Issuer, T> items = new EnumMap<>(Issuer.class);
  private final String kind;

  IssuerRegistry(List<T> items, String kind) {
    this.kind = kind;
    for (T item : items) {
      if (this.items.put(item.issuer(), item) != null) {
        throw new IllegalStateException("Two " + kind + " registered for " + item.issuer());
      }
    }
  }

  Optional<T> find(Issuer issuer) {
    return Optional.ofNullable(items.get(issuer));
  }

  T require(Issuer issuer) {
    return find(issuer).orElseThrow(() -> new IssuerNotSupportedException(issuer, kind));
  }
}
