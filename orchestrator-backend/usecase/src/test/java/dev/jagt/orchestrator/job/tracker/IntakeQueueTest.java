package dev.jagt.orchestrator.job.tracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class IntakeQueueTest {

  private final IntakeCandidates candidates = mock(IntakeCandidates.class);
  private final IntakeHistory history = mock(IntakeHistory.class);
  private final IntakePause pause = mock(IntakePause.class);
  private final IntakeQueue queue = new IntakeQueue(candidates, history, pause);
  private final TrackerConfig tracker = TrackerConfig.defaults();

  @Test
  void offersNoItemAndAsksNoTrackerWhilePaused() {
    when(pause.holds(tracker)).thenReturn(true);

    Optional<List<IntakeCandidates.Ready>> waiting = queue.waiting(tracker);

    assertThat(waiting).contains(List.of());
    verify(candidates, never()).waiting(Set.of());
  }

  @Test
  void offersTheReadyItemsNotYetHeldWhileNotPaused() {
    IntakeCandidates.Ready ready =
        new IntakeCandidates.Ready(TicketFacts.defaults().withKey("ABC-42"), TokenUsage.NONE);
    when(history.held()).thenReturn(Set.of("ABC-1"));
    when(candidates.waiting(Set.of("ABC-1"))).thenReturn(Optional.of(List.of(ready)));

    Optional<List<IntakeCandidates.Ready>> waiting = queue.waiting(tracker);

    assertThat(waiting).contains(List.of(ready));
  }
}
