package it.datafinance.scrape_engine.adapter.out.scrape_queue;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import it.datafinance.scrape_engine.adapter.out.scrape_queue.config.ScrapeQueueProperties;
import it.datafinance.scrape_engine.application.exception.ScrapeQueueFullException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class VirtualThreadScrapeRunQueueTest {

  private static VirtualThreadScrapeRunQueue queue(int capacity) {
    return new VirtualThreadScrapeRunQueue(
        new ScrapeQueueProperties(capacity, Duration.ofSeconds(5)));
  }

  @Test
  void should_runTasksOneAtATimeInOrder_when_enqueued() throws Exception {
    VirtualThreadScrapeRunQueue queue = queue(5);
    List<String> events = new CopyOnWriteArrayList<>();
    CountDownLatch done = new CountDownLatch(2);
    queue.enqueue(
        "a",
        () -> {
          events.add("a-start");
          sleep(50);
          events.add("a-end");
          done.countDown();
        });
    queue.enqueue(
        "b",
        () -> {
          events.add("b-start");
          done.countDown();
        });

    boolean finished = done.await(5, TimeUnit.SECONDS);
    queue.stop();

    assertSoftly(softly -> {
      softly.assertThat(finished).isTrue();
      softly.assertThat(events).containsExactly("a-start", "a-end", "b-start");
    });
  }

  @Test
  void should_throwQueueFull_when_capacityIsExceeded() throws Exception {
    VirtualThreadScrapeRunQueue queue = queue(1);
    CountDownLatch release = new CountDownLatch(1);
    CountDownLatch started = new CountDownLatch(1);
    queue.enqueue(
        "running",
        () -> {
          started.countDown();
          await(release);
        });
    assertSoftly(softly -> softly.assertThat(awaited(started)).isTrue());
    queue.enqueue("waiting", () -> {});

    try {
      assertSoftly(softly ->
          softly
              .assertThatThrownBy(() -> queue.enqueue("rejected", () -> {}))
              .isInstanceOf(ScrapeQueueFullException.class));
    } finally {
      release.countDown();
      queue.stop();
    }
  }

  @Test
  void should_keepRunning_when_taskThrows() throws Exception {
    VirtualThreadScrapeRunQueue queue = queue(5);
    CountDownLatch done = new CountDownLatch(1);
    queue.enqueue(
        "bad",
        () -> {
          throw new IllegalStateException("boom");
        });
    queue.enqueue("good", done::countDown);

    boolean finished = done.await(5, TimeUnit.SECONDS);
    queue.stop();

    assertSoftly(softly -> softly.assertThat(finished).isTrue());
  }

  @Test
  void should_interruptRunningTask_when_closed() throws Exception {
    VirtualThreadScrapeRunQueue queue = queue(5);
    CountDownLatch started = new CountDownLatch(1);
    CountDownLatch interrupted = new CountDownLatch(1);
    queue.enqueue(
        "long",
        () -> {
          started.countDown();
          try {
            Thread.sleep(60_000);
          } catch (InterruptedException e) {
            interrupted.countDown();
          }
        });
    boolean running = started.await(5, TimeUnit.SECONDS);

    queue.stop();

    assertSoftly(softly -> {
      softly.assertThat(running).isTrue();
      softly.assertThat(interrupted.getCount()).isZero();
    });
  }

  private static boolean awaited(CountDownLatch latch) {
    try {
      return latch.await(5, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return false;
    }
  }

  private static void sleep(long millis) {
    try {
      Thread.sleep(millis);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  private static void await(CountDownLatch latch) {
    try {
      latch.await();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }
}
