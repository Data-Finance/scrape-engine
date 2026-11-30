package it.datafinance.scrape_engine.adapter.out.scraper.common;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Recognises ISIN codes, such as {@code IT0005506610}. */
public final class Isin {

  private static final Pattern ISIN =
      Pattern.compile("(?<![A-Z0-9])[A-Z]{2}[A-Z0-9]{9}[0-9](?![A-Z0-9])");

  private Isin() {}

  /** The first ISIN found in the text, such as a file name. */
  public static Optional<String> find(String text) {
    Matcher matcher = ISIN.matcher(text);
    return matcher.find() ? Optional.of(matcher.group()) : Optional.empty();
  }

  /** Whether the whole value is an ISIN. */
  public static boolean isValid(String value) {
    return ISIN.matcher(value).matches();
  }
}
