package dev.jagt.orchestrator.service.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.assistant.ReviewReader;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;

class ReviewRoundTest {

  private final ReviewReader reader = mock(ReviewReader.class);
  private final CodeHost host = mock(CodeHost.class);
  private final ReviewRound round = new ReviewRound(reader, host);
  private final Answer<ReviewFacts> quietRound =
      new Answer<>(
          Optional.of(
              new ReviewFacts(
                  new ReviewFacts.Request(true, false, false, false, 7),
                  new ReviewFacts.Pipeline("success", "", ""),
                  new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0))),
          TokenUsage.NONE);
  private final Answer<ReviewFacts> renamedFirst =
      new Answer<>(
          Optional.of(
              new ReviewFacts(
                  new ReviewFacts.Request(true, false, false, false, 7),
                  new ReviewFacts.Pipeline("success", "", ""),
                  new ReviewFacts.Discussion(
                      List.of("rename x"), List.of(), List.of("101187"), 0))),
          TokenUsage.NONE);
  private final Answer<ReviewFacts> renamedSecond =
      new Answer<>(
          Optional.of(
              new ReviewFacts(
                  new ReviewFacts.Request(true, false, false, false, 7),
                  new ReviewFacts.Pipeline("success", "", ""),
                  new ReviewFacts.Discussion(
                      List.of("rename x"), List.of(), List.of("101219"), 0))),
          TokenUsage.NONE);
  private final Answer<String> openAtEight =
      new Answer<>(Optional.of("OPEN 2026-11-09T08:00:00Z abc123"), TokenUsage.NONE);
  private final Answer<OpenThreads> noNotes =
      new Answer<>(Optional.of(OpenThreads.NONE), TokenUsage.NONE);

  @BeforeEach
  void readsQuietRoundWithNoNotesUnlessTestSaysOtherwise() {
    when(reader.read("ABC-1", "http://mr/1")).thenReturn(quietRound);
    when(host.openThreads("proj", "http://mr/1")).thenReturn(noNotes);
  }

  @Test
  void readsTheSameRoundTwiceWhereTheModelWroteOtherNoteIdsButTheHostGivesTheSame() {
    when(reader.read("ABC-1", "http://mr/1")).thenReturn(renamedFirst).thenReturn(renamedSecond);
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(Answer.unavailable());
    when(host.openThreads("proj", "http://mr/1"))
        .thenReturn(
            new Answer<>(
                Optional.of(OpenThreads.of(List.of("301"), List.of(), "")), TokenUsage.NONE));

    ReviewFacts first = round.read("ABC-1", "proj", "http://mr/1").facts().orElseThrow();
    ReviewFacts second = round.read("ABC-1", "proj", "http://mr/1").facts().orElseThrow();

    assertThat(first.noteKey().sameAs(second.noteKey())).isTrue();
    assertThat(first.discussion().newestNotes()).containsExactly("301");
  }

  @Test
  void carriesNoNoteIdWhereTheHostCouldNotBeAsked() {
    when(reader.read("ABC-1", "http://mr/1")).thenReturn(renamedFirst);
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(Answer.unavailable());
    when(host.openThreads("proj", "http://mr/1"))
        .thenReturn(Answer.failed(TokenUsage.NONE, "gh exited 1"));

    ReviewFacts facts = round.read("ABC-1", "proj", "http://mr/1").facts().orElseThrow();

    assertThat(facts.discussion().newestNotes()).isEmpty();
  }

  @Test
  void asksTheHostForNoNotesOfRequestTheModelFoundMissing() {
    when(reader.read("ABC-1", "http://mr/1"))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    new ReviewFacts(
                        new ReviewFacts.Request(false, false, false, false, 0),
                        new ReviewFacts.Pipeline("", "", ""),
                        new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0))),
                TokenUsage.NONE));
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(Answer.unavailable());

    round.read("ABC-1", "proj", "http://mr/1");

    verify(host, never()).openThreads("proj", "http://mr/1");
  }

  @Test
  void keepsTheLastVerdictAndPaysForNoReadWhenPollFindsTheRequestUnchanged() {
    when(reader.read("ABC-1", "http://mr/1"))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    new ReviewFacts(
                        new ReviewFacts.Request(true, true, false, false, 7),
                        new ReviewFacts.Pipeline("success", "", ""),
                        new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0))),
                new TokenUsage(1, 900, 0, 40, 0.06)));
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(openAtEight);

    OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read("ABC-1", "proj", "http://mr/1"));
    Answer<ReviewFacts> second =
        OriginContext.as(
            ActionOrigin.AUTO_REVIEW, () -> round.read("ABC-1", "proj", "http://mr/1"));

    verify(reader, times(1)).read("ABC-1", "http://mr/1");
    assertThat(second.facts().orElseThrow().request().approved()).isTrue();
    assertThat(second.usage()).isEqualTo(TokenUsage.NONE);
  }

  @Test
  void readsTheRequestAgainWhenPollFindsItsFingerprintChanged() {
    when(host.requestFingerprint("proj", "http://mr/1"))
        .thenReturn(openAtEight)
        .thenReturn(new Answer<>(Optional.of("OPEN 2026-11-09T08:30:00Z abc123"), TokenUsage.NONE));

    OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read("ABC-1", "proj", "http://mr/1"));
    OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read("ABC-1", "proj", "http://mr/1"));

    verify(reader, times(2)).read("ABC-1", "http://mr/1");
  }

  @Test
  void readsTheRequestAgainWhenPollFindsNewNoteUnderAnUnchangedFingerprint() {
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(openAtEight);
    when(host.openThreads("proj", "http://mr/1"))
        .thenReturn(noNotes)
        .thenReturn(
            new Answer<>(
                Optional.of(OpenThreads.of(List.of("301"), List.of(), "")), TokenUsage.NONE));

    OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read("ABC-1", "proj", "http://mr/1"));
    OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read("ABC-1", "proj", "http://mr/1"));

    verify(reader, times(2)).read("ABC-1", "http://mr/1");
  }

  @ParameterizedTest
  @NullAndEmptySource
  void readsTheRequestOnEveryPollWhereTheHostGivesNoFingerprint(String fingerprint) {
    when(host.requestFingerprint("proj", "http://mr/1"))
        .thenReturn(new Answer<>(Optional.ofNullable(fingerprint), TokenUsage.NONE));

    OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read("ABC-1", "proj", "http://mr/1"));
    OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read("ABC-1", "proj", "http://mr/1"));

    verify(reader, times(2)).read("ABC-1", "http://mr/1");
  }

  @Test
  void readsAnUnchangedRequestAgainWhenHumanAsksForTheSweep() {
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(openAtEight);

    OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read("ABC-1", "proj", "http://mr/1"));
    OriginContext.as(ActionOrigin.BOARD, () -> round.read("ABC-1", "proj", "http://mr/1"));

    verify(reader, times(2)).read("ABC-1", "http://mr/1");
  }
}
