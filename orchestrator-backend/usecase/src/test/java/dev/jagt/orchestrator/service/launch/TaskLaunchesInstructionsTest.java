package dev.jagt.orchestrator.service.launch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.CommandAssistant;
import dev.jagt.orchestrator.service.TaskBranchLookup;
import dev.jagt.orchestrator.service.TaskProvisioning;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.launch.LaunchRequest;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class TaskLaunchesInstructionsTest {

  private final TaskProvisioning provisioning = mock(TaskProvisioning.class);
  private final TaskBranchLookup branches = mock(TaskBranchLookup.class);
  private final TicketPlacement placement = mock(TicketPlacement.class);
  private final TaskLaunches launches =
      new TaskLaunches(
          provisioning,
          branches,
          placement,
          new WrittenTaskNames(
              mock(CommandAssistant.class, _ -> Answer.unavailable()), mock(UsageTracker.class)));
  private final ArgumentCaptor<NewTask> created = ArgumentCaptor.captor();
  private final TicketFacts widget =
      TicketFacts.defaults()
          .withExists(true)
          .withKey("ABC-1")
          .withTitle("Widget layout is off")
          .withUrl("https://tracker/ABC-1");

  @Test
  @Tag("scenario:task-start/a-task-starts")
  void endsTheInstructionsWithWhatTheTrackerSaysAboutReadingTheItem() {
    when(branches.strategyForExisting("ABC-1", "demo")).thenReturn(BranchStrategy.FRESH);
    when(placement.place(eq("ABC-1"), any(), any()))
        .thenReturn(new TicketPlacement.Placed(widget, List.of("demo")));
    when(placement.detailsHint(widget)).thenReturn("Its text: the body. Then work.");

    launches.ticket(
        LaunchRequest.of("ABC-1").withProject("demo"),
        List.of("demo"),
        Billed.read(widget, TokenUsage.NONE));

    verify(provisioning).initializeTask(created.capture());
    assertThat(created.getValue().instructions()).endsWith(". Its text: the body. Then work.");
  }
}
