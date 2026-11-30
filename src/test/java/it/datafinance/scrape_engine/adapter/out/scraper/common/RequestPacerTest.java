package it.datafinance.scrape_engine.adapter.out.scraper.common;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RequestPacerTest {

  private long now;
  private final List<Duration> sleeps = new ArrayList<>();

  private RequestPacer pacer(Duration minInterval) {
    return new RequestPacer(
        minInterval,
        () -> now,
        duration -> {
          sleeps.add(duration);
          now += duration.toNanos();
        });
  }

  @Test
  void should_notWait_when_itIsTheFirstRequest() throws InterruptedException {
    RequestPacer pacer = pacer(Duration.ofSeconds(2));

    pacer.awaitTurn();

    assertSoftly(softly -> softly.assertThat(sleeps).isEmpty());
  }

  @Test
  void should_waitTheRemainingInterval_when_previousRequestEndedRecently()
      throws InterruptedException {
    RequestPacer pacer = pacer(Duration.ofSeconds(2));
    pacer.awaitTurn();
    pacer.release();
    now += Duration.ofMillis(500).toNanos();

    pacer.awaitTurn();

    assertSoftly(softly -> softly.assertThat(sleeps).containsExactly(Duration.ofMillis(1500)));
  }

  @Test
  void should_notWait_when_intervalHasAlreadyElapsed() throws InterruptedException {
    RequestPacer pacer = pacer(Duration.ofSeconds(2));
    pacer.awaitTurn();
    pacer.release();
    now += Duration.ofSeconds(3).toNanos();

    pacer.awaitTurn();

    assertSoftly(softly -> softly.assertThat(sleeps).isEmpty());
  }

  @Test
  void should_neverWait_when_intervalIsZero() throws InterruptedException {
    RequestPacer pacer = pacer(Duration.ZERO);

    pacer.awaitTurn();
    pacer.release();
    pacer.awaitTurn();

    assertSoftly(softly -> softly.assertThat(sleeps).isEmpty());
  }

  @Test
  void should_holdSecondRequestUntilFirstReleases_when_twoThreadsAskForTheirTurn()
      throws InterruptedException {
    RequestPacer pacer = pacer(Duration.ofSeconds(2));
    pacer.awaitTurn();
    Thread second =
        Thread.ofPlatform()
            .start(() -> {
              try {
                pacer.awaitTurn();
                pacer.release();
              } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
              }
            });
    while (second.getState() != Thread.State.WAITING) {
      Thread.onSpinWait();
    }
    List<Duration> sleepsWhileHeld = List.copyOf(sleeps);

    pacer.release();
    second.join();

    assertSoftly(softly -> {
      softly.assertThat(sleepsWhileHeld).isEmpty();
      softly.assertThat(sleeps).containsExactly(Duration.ofSeconds(2));
    });
  }
}
