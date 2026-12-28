package dev.jagt.orchestrator.service.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.assistant.ReviewReader;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ReviewRoundTest {

  private final ReviewRoundWorldModel world = ReviewRoundWorldModel.of();
  private final ReviewReader reader = world.reader();
  private final CodeHost host = world.host();
  private final ReviewRound round = world.round();
  private final TaskProject task = new TaskProject("ABC-1", "proj");
  private final Billed<ReviewFacts> renamedFirst =
      Billed.read(
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(List.of("rename x"), List.of(), List.of("101187"), 0)),
          TokenUsage.NONE);
  private final Billed<ReviewFacts> renamedSecond =
      Billed.read(
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(List.of("rename x"), List.of(), List.of("101219"), 0)),
          TokenUsage.NONE);
  private final Reading<String> openAtEight =
      new Reading.Read<>("OPEN 2026-11-09T08:00:00Z abc123");
  private final Reading<OpenThreads> noNotes = new Reading.Read<>(OpenThreads.NONE);

  static Stream<Reading<String>> fingerprintsGivingNothingToCompare() {
    return Stream.of(new Reading.Gone<>(), new Reading.Read<>(""));
  }

  @Test
  void readsTheSameRoundTwiceWhereTheModelWroteOtherNoteIdsButTheHostGivesTheSame() {
    when(reader.read("ABC-1", "http://mr/1")).thenReturn(renamedFirst).thenReturn(renamedSecond);
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(new Reading.Gone<>());
    when(host.openThreads("proj", "http://mr/1"))
        .thenReturn(new Reading.Read<>(OpenThreads.of(List.of("301"), List.of(), "")));

    ReviewFacts first = round.read(task, "http://mr/1").facts().orElseThrow();
    ReviewFacts second = round.read(task, "http://mr/1").facts().orElseThrow();

    assertThat(first.discussion().newestNotes()).containsExactly("301");
    assertThat(second.discussion().newestNotes()).containsExactly("301");
  }

  @Test
  void carriesNoNoteIdWhereTheHostCouldNotBeAsked() {
    when(reader.read("ABC-1", "http://mr/1")).thenReturn(renamedFirst);
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(new Reading.Gone<>());
    when(host.openThreads("proj", "http://mr/1"))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    ReviewFacts facts = round.read(task, "http://mr/1").facts().orElseThrow();

    assertThat(facts.discussion().newestNotes()).isEmpty();
  }

  @Test
  void asksTheHostForNoNotesOfRequestTheModelFoundMissing() {
    when(reader.read("ABC-1", "http://mr/1"))
        .thenReturn(
            Billed.read(
                new ReviewFacts(
                    new ReviewFacts.Request(false, false, false, false, 0),
                    new ReviewFacts.Pipeline("", "", ""),
                    new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0)),
                TokenUsage.NONE));
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(new Reading.Gone<>());

    round.read(task, "http://mr/1");

    verify(host, never()).openThreads("proj", "http://mr/1");
  }

  @Test
  void keepsTheLastVerdictAndPaysForNoReadWhenPollFindsTheRequestUnchanged() {
    when(reader.read("ABC-1", "http://mr/1"))
        .thenReturn(
            Billed.read(
                new ReviewFacts(
                    new ReviewFacts.Request(true, true, false, false, 7),
                    new ReviewFacts.Pipeline("success", "", ""),
                    new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0)),
                new TokenUsage(1, 900, 0, 40, 0.06)));
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(openAtEight);

    OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read(task, "http://mr/1"));
    Answer<ReviewFacts> second =
        OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read(task, "http://mr/1"));

    verify(reader, times(1)).read("ABC-1", "http://mr/1");
    assertThat(second.facts().orElseThrow().request().approved()).isTrue();
    assertThat(second.usage()).isEqualTo(TokenUsage.NONE);
  }

  @Test
  void readsTheRequestAgainWhenPollFindsItsFingerprintChanged() {
    when(host.requestFingerprint("proj", "http://mr/1"))
        .thenReturn(openAtEight)
        .thenReturn(new Reading.Read<>("OPEN 2026-11-09T08:30:00Z abc123"));

    OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read(task, "http://mr/1"));
    OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read(task, "http://mr/1"));

    verify(reader, times(2)).read("ABC-1", "http://mr/1");
  }

  @Test
  void readsTheRequestAgainWhenPollFindsNewNoteUnderAnUnchangedFingerprint() {
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(openAtEight);
    when(host.openThreads("proj", "http://mr/1"))
        .thenReturn(noNotes)
        .thenReturn(new Reading.Read<>(OpenThreads.of(List.of("301"), List.of(), "")));

    OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read(task, "http://mr/1"));
    OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read(task, "http://mr/1"));

    verify(reader, times(2)).read("ABC-1", "http://mr/1");
  }

  @ParameterizedTest
  @MethodSource("fingerprintsGivingNothingToCompare")
  void readsTheRequestOnEveryPollWhereTheHostGivesNoFingerprint(Reading<String> fingerprint) {
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(fingerprint);

    OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read(task, "http://mr/1"));
    OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read(task, "http://mr/1"));

    verify(reader, times(2)).read("ABC-1", "http://mr/1");
  }

  @Test
  void keepsTheLastVerdictOfEachOfTheLatestSixtyFourRequests() {
    when(reader.read(eq("ABC-1"), anyString())).thenReturn(world.quietRound());
    when(host.openThreads(eq("proj"), anyString())).thenReturn(noNotes);
    when(host.requestFingerprint(eq("proj"), anyString())).thenReturn(openAtEight);

    IntStream.rangeClosed(1, 64)
        .forEach(number ->
            OriginContext.as(
                ActionOrigin.AUTO_REVIEW, () -> round.read(task, "http://mr/" + number)));
    OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read(task, "http://mr/1"));

    verify(reader, times(1)).read("ABC-1", "http://mr/1");
  }

  @Test
  void readsAnUnchangedRequestAgainWhenHumanAsksForTheSweep() {
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(openAtEight);

    OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read(task, "http://mr/1"));
    OriginContext.as(ActionOrigin.BOARD, () -> round.read(task, "http://mr/1"));

    verify(reader, times(2)).read("ABC-1", "http://mr/1");
  }
}
