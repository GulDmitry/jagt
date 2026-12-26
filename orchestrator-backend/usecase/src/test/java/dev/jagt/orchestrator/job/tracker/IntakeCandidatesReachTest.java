package dev.jagt.orchestrator.job.tracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.assistant.TicketReader;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class IntakeCandidatesReachTest {

  private final Assistants assistants = mock(Assistants.class, RETURNS_DEEP_STUBS);
  private final TicketReader tickets = mock(TicketReader.class);
  private final TrackerWorkflow workflow = mock(TrackerWorkflow.class);
  private final Reach reach = mock(Reach.class);
  private final IntakeCandidates candidates =
      new IntakeCandidates(assistants, tickets, workflow, reach);

  @Test
  void raisesAnOptionalLostReachAndStartsNothingWhenTheSearchIsRefusedForItsToken() {
    when(workflow.id()).thenReturn("jira");
    when(workflow.candidateQuery()).thenReturn("whatever is ready");
    when(assistants.tracker().findCandidates("whatever is ready"))
        .thenReturn(
            new Billed<>(
                new Reading.Refused<>("tracker"), TokenUsage.NONE, "HTTP 401 Unauthorized", 0));

    Optional<List<IntakeCandidates.Ready>> found = candidates.waiting(Set.of());

    assertThat(found).isEmpty();
    verify(reach)
        .lost(
            new ReachLost("intake", "jira", List.of(), "HTTP 401 Unauthorized")
                .withNeed(ReachNeed.OPTIONAL));
  }

  @Test
  void raisesNoLostReachWhenTheSearchFailsForAnotherCause() {
    when(workflow.id()).thenReturn("jira");
    when(workflow.candidateQuery()).thenReturn("whatever is ready");
    when(assistants.tracker().findCandidates("whatever is ready"))
        .thenReturn(
            new Billed<>(
                new Reading.Unreadable<>(Observation.Cause.FAILED),
                TokenUsage.NONE,
                "timed out",
                0));

    candidates.waiting(Set.of());

    verify(reach, never()).lost(any());
  }

  @Test
  void clearsTheMarkWhenTheSearchAnswers() {
    when(workflow.id()).thenReturn("jira");
    when(workflow.candidateQuery()).thenReturn("whatever is ready");
    when(assistants.tracker().findCandidates("whatever is ready"))
        .thenReturn(Billed.read(List.of(), TokenUsage.NONE));

    candidates.waiting(Set.of());

    verify(reach).reached("intake", "jira");
  }

  @Test
  void raisesAnOptionalLostReachWhenAnItemReadIsRefusedForItsToken() {
    when(workflow.id()).thenReturn("jira");
    when(workflow.candidateQuery()).thenReturn("whatever is ready");
    when(workflow.isItemKey("ABC-42")).thenReturn(true);
    when(assistants.tracker().findCandidates("whatever is ready"))
        .thenReturn(Billed.read(List.of("ABC-42"), TokenUsage.NONE));
    when(tickets.read("ABC-42"))
        .thenReturn(
            new Billed<>(
                new Reading.Unreadable<>(Observation.Cause.FAILED),
                TokenUsage.NONE,
                "token expired",
                0));

    candidates.waiting(Set.of());

    verify(reach)
        .lost(
            new ReachLost("intake", "jira", List.of(), "token expired")
                .withNeed(ReachNeed.OPTIONAL));
  }
}
