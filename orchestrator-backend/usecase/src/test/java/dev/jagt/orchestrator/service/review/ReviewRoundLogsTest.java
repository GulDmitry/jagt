package dev.jagt.orchestrator.service.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ReviewRoundLogsTest {

  private final ReviewRoundWorldModel world = ReviewRoundWorldModel.of();
  private final CodeHost host = world.host();
  private final ReviewRound round = world.round();
  private final TaskProject task = new TaskProject("ABC-1", "proj");

  static Stream<Reading<String>> fingerprintsTheHostAnswered() {
    return Stream.of(new Reading.Gone<>(), new Reading.Read<>("OPEN abc123"));
  }

  @Test
  void warnsWhereTheHostCouldNotGiveTheNoteIds() {
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(new Reading.Gone<>());
    when(host.openThreads("proj", "http://mr/1"))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    try (FakeLogCapture log = new FakeLogCapture(ReviewRound.class)) {
      round.read(task, "http://mr/1");

      assertThat(log.events())
          .filteredOn(event -> "note ids not read".equals(event.getMessage()))
          .hasSize(1)
          .flatExtracting(ILoggingEvent::getKeyValuePairs)
          .extracting(pair -> pair.key)
          .contains("ref", "cause");
    }
  }

  @Test
  void warnsNothingAboutNoteIdsWhereTheHostGaveThem() {
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(new Reading.Gone<>());

    try (FakeLogCapture log = new FakeLogCapture(ReviewRound.class)) {
      round.read(task, "http://mr/1");

      assertThat(log.events())
          .filteredOn(event -> "note ids not read".equals(event.getMessage()))
          .isEmpty();
    }
  }

  @Test
  void warnsWhereTheHostCouldNotGiveTheRequestFingerprint() {
    when(host.requestFingerprint("proj", "http://mr/1"))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    try (FakeLogCapture log = new FakeLogCapture(ReviewRound.class)) {
      round.read(task, "http://mr/1");

      assertThat(log.events())
          .filteredOn(event -> "request fingerprint not read".equals(event.getMessage()))
          .hasSize(1)
          .flatExtracting(ILoggingEvent::getKeyValuePairs)
          .extracting(pair -> pair.key)
          .contains("ref", "cause", "effect");
    }
  }

  @ParameterizedTest
  @MethodSource("fingerprintsTheHostAnswered")
  void warnsNothingAboutTheFingerprintWhereTheHostAnswered(Reading<String> fingerprint) {
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(fingerprint);

    try (FakeLogCapture log = new FakeLogCapture(ReviewRound.class)) {
      round.read(task, "http://mr/1");

      assertThat(log.events())
          .filteredOn(event -> "request fingerprint not read".equals(event.getMessage()))
          .isEmpty();
    }
  }
}
