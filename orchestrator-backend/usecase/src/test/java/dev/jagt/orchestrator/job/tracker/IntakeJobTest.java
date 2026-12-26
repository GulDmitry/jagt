package dev.jagt.orchestrator.job.tracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class IntakeJobTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final IntakeQueue queue = mock(IntakeQueue.class);
  private final IntakeStart starts = mock(IntakeStart.class);
  private final IntakeScreen screen = mock(IntakeScreen.class);
  private final IntakeJob job = new IntakeJob(configService, queue, starts, screen);

  @Test
  void takesNothingOffTheTrackerWhileIntakeIsOff() {
    when(configService.load()).thenReturn(ConfigFile.defaults());

    job.run();

    verify(queue, never()).waiting(any());
  }

  @Test
  void takesNothingOffTheTrackerWhileStageNameIsStillBlank() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    TrackerConfig.defaults()
                        .withMode("both")
                        .withWorkflow("jira")
                        .withAssignee("jdoe")
                        .withStartStatus("In Progress")));

    job.run();

    verify(queue, never()).waiting(any());
  }

  @Test
  void stopsThePollAtTheFirstItemThatCouldNotStart() {
    IntakeCandidates.Ready first =
        new IntakeCandidates.Ready(TicketFacts.defaults().withKey("ABC-1"), TokenUsage.NONE);
    IntakeCandidates.Ready second =
        new IntakeCandidates.Ready(TicketFacts.defaults().withKey("ABC-2"), TokenUsage.NONE);
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    new TrackerConfig(
                        "both", "jira", "jdoe", "In Progress", "Ready for Stage", null)));
    when(queue.waiting(any())).thenReturn(Optional.of(List.of(first, second)));
    when(starts.start(first)).thenReturn(JobOutcome.skipped("the routing of an item was unread"));

    job.run();

    verify(starts, never()).start(second);
  }

  @Test
  void startsNoTaskOnAnItemTheScreenHoldsBackAndStillStartsTheNext() {
    IntakeCandidates.Ready refused =
        new IntakeCandidates.Ready(TicketFacts.defaults().withKey("ABC-1"), TokenUsage.NONE);
    IntakeCandidates.Ready allowed =
        new IntakeCandidates.Ready(TicketFacts.defaults().withKey("ABC-2"), TokenUsage.NONE);
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    TrackerConfig.defaults()
                        .withMode("take")
                        .withWorkflow("jira")
                        .withAssignee("jdoe")
                        .withStartStatus("In Progress")));
    when(queue.waiting(any())).thenReturn(Optional.of(List.of(refused, allowed)));
    when(screen.holdsBack(refused.item())).thenReturn(true);
    when(starts.start(allowed)).thenReturn(JobOutcome.ran());

    job.run();

    verify(starts, never()).start(refused);
    verify(starts).start(allowed);
  }

  @Test
  void opensTaskAsTheTrackers() {
    IntakeCandidates.Ready ready =
        new IntakeCandidates.Ready(TicketFacts.defaults().withKey("ABC-42"), TokenUsage.NONE);
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    new TrackerConfig(
                        "both", "jira", "jdoe", "In Progress", "Ready for Stage", null)));
    when(queue.waiting(any())).thenReturn(Optional.of(List.of(ready)));
    AtomicReference<ActionOrigin> openedBy = new AtomicReference<>();
    when(starts.start(ready))
        .thenAnswer(_ -> {
          openedBy.set(OriginContext.current());
          return JobOutcome.ran();
        });

    job.run();

    assertThat(openedBy.get()).isEqualTo(ActionOrigin.TRACKER);
  }
}
