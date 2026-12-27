package dev.jagt.orchestrator.service.review;

import static dev.jagt.orchestrator.service.review.TestBilledReviewFactsBuilder.billedReviewFacts;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.service.assistant.ReviewReader;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ReviewRoundLogTest {

  private final ReviewReader reader = mock(ReviewReader.class);
  private final CodeHost host = mock(CodeHost.class);
  private final ReviewRound round = new ReviewRound(reader, host, new ReachLedger());
  private final TaskProject task = new TaskProject("ABC-1", "proj");

  static Stream<Reading<String>> fingerprintsTheHostAnswered() {
    return Stream.of(new Reading.Read<>("OPEN abc"), new Reading.Gone<>());
  }

  @BeforeEach
  void modelReadsAnExistingRequest() {
    when(reader.read("ABC-1", "http://mr/1")).thenReturn(billedReviewFacts().build());
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(new Reading.Gone<>());
    when(host.openThreads("proj", "http://mr/1")).thenReturn(new Reading.Read<>(OpenThreads.NONE));
  }

  @Test
  void warnsOnceWhereTheHostCouldNotReadTheNoteIds() {
    when(host.openThreads("proj", "http://mr/1"))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.UNPARSED));
    try (FakeLogCapture log = new FakeLogCapture(ReviewRound.class)) {
      round.read(task, "http://mr/1");

      assertThat(log.events())
          .filteredOn(event -> event.getLevel() == Level.WARN)
          .extracting(ILoggingEvent::getMessage)
          .containsExactly("note ids not read");
    }
  }

  @Test
  void warnsNothingWhereTheHostReadTheNoteIds() {
    try (FakeLogCapture log = new FakeLogCapture(ReviewRound.class)) {
      round.read(task, "http://mr/1");

      assertThat(log.events()).extracting(ILoggingEvent::getLevel).doesNotContain(Level.WARN);
    }
  }

  @Test
  void warnsOnceWhereTheHostCouldNotReadTheFingerprint() {
    when(host.requestFingerprint("proj", "http://mr/1"))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.UNPARSED));
    try (FakeLogCapture log = new FakeLogCapture(ReviewRound.class)) {
      round.read(task, "http://mr/1");

      assertThat(log.events())
          .filteredOn(event -> event.getLevel() == Level.WARN)
          .singleElement()
          .extracting(ILoggingEvent::getMessage)
          .isEqualTo("request fingerprint not read");
    }
  }

  @ParameterizedTest
  @MethodSource("fingerprintsTheHostAnswered")
  void warnsNothingWhereTheHostAnsweredTheFingerprint(Reading<String> fingerprint) {
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(fingerprint);
    try (FakeLogCapture log = new FakeLogCapture(ReviewRound.class)) {
      round.read(task, "http://mr/1");

      assertThat(log.events()).extracting(ILoggingEvent::getLevel).doesNotContain(Level.WARN);
    }
  }
}
