package dev.jagt.orchestrator.service.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.assistant.ReviewReader;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReviewRoundFailedReadTest {

  private final ReviewReader reader = mock(ReviewReader.class);
  private final CodeHost host = mock(CodeHost.class);
  private final ReviewRound round = new ReviewRound(reader, host, new ReachLedger());
  private final TaskProject task = new TaskProject("ABC-1", "proj");
  private final Reading<String> openAtEight =
      new Reading.Read<>("OPEN 2026-11-09T08:00:00Z abc123");

  @BeforeEach
  void hostHoldsNoNotes() {
    when(host.openThreads("proj", "http://mr/1")).thenReturn(new Reading.Read<>(OpenThreads.NONE));
  }

  @Test
  void keepsTheFailedReadAndPaysForNoReadWhenPollFindsTheRequestUnchanged() {
    when(reader.read("ABC-1", "http://mr/1"))
        .thenReturn(
            new Billed<>(
                new Reading.Unreadable<>(Observation.Cause.FAILED),
                new TokenUsage(40, 900, 0, 40, 6.0),
                "lists 23 of 173",
                0));
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(openAtEight);

    Answer<ReviewFacts> first =
        OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read(task, "http://mr/1"));
    Answer<ReviewFacts> second =
        OriginContext.as(ActionOrigin.AUTO_REVIEW, () -> round.read(task, "http://mr/1"));

    verify(reader, times(1)).read("ABC-1", "http://mr/1");
    assertThat(first.failure()).isEqualTo("lists 23 of 173");
    assertThat(second.facts()).isEmpty();
    assertThat(second.failure()).isEqualTo("lists 23 of 173");
    assertThat(second.usage()).isEqualTo(TokenUsage.NONE);
  }
}
