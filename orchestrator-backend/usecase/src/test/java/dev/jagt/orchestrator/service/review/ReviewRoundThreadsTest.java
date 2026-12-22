package dev.jagt.orchestrator.service.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.service.assistant.ReviewReader;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReviewRoundThreadsTest {

  private final ReviewReader reader = mock(ReviewReader.class);
  private final CodeHost host = mock(CodeHost.class);
  private final ReviewRound round = new ReviewRound(reader, host, new ReachLedger());
  private final TaskProject task = new TaskProject("ABC-1", "proj");

  @BeforeEach
  void modelReadsRequestWithNoThreadAndHostHasNoFingerprint() {
    when(reader.read("ABC-1", "http://mr/1"))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    new ReviewFacts(
                        new ReviewFacts.Request(true, false, false, false, 7),
                        new ReviewFacts.Pipeline("success", "", ""),
                        new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0))),
                TokenUsage.NONE));
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(Answer.unavailable());
  }

  @Test
  void carriesTheHostsOldestThreadsWithTheirTextAndTotalWhereTheModelReadNone() {
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(Answer.unavailable());
    when(host.openThreads("proj", "http://mr/1"))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    new OpenThreads(
                        List.of("301"), List.of("http://mr/1#note_1\nrev: fix this"), 173, "bot")),
                TokenUsage.NONE));

    ReviewFacts facts = round.read(task, "http://mr/1").facts().orElseThrow();

    assertThat(facts.discussion().threads()).containsExactly("http://mr/1#note_1\nrev: fix this");
    assertThat(facts.discussion().omitted()).isEqualTo(172);
    assertThat(facts.discussion().newestNotes()).containsExactly("301");
    verify(reader, times(1)).read("ABC-1", "http://mr/1");
  }

  @Test
  void movesTheHostsThreadTheAgentAnsweredLastToTheOnesAwaitingTheReviewer() {
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(Answer.unavailable());
    when(host.openThreads("proj", "http://mr/1"))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    new OpenThreads(
                        List.of(),
                        List.of("http://mr/1#note_1\nrev: why?\nbot: because"),
                        1,
                        "bot")),
                TokenUsage.NONE));

    ReviewFacts facts = round.read(task, "http://mr/1").facts().orElseThrow();

    assertThat(facts.discussion().threads()).isEmpty();
    assertThat(facts.discussion().awaitingReviewer())
        .containsExactly("http://mr/1#note_1\nrev: why?\nbot: because");
  }
}
