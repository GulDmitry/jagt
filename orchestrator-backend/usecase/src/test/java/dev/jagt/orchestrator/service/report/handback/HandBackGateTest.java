package dev.jagt.orchestrator.service.report.handback;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.Reported;
import dev.jagt.orchestrator.service.HandBackDue;
import dev.jagt.orchestrator.service.PartSessions;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.delivery.JagtDeliveries;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HandBackGateTest {

  private final HandBackDue due = mock(HandBackDue.class);
  private final ProtectedHandBack protectedPaths = mock(ProtectedHandBack.class);
  private final PartSessions parts = mock(PartSessions.class);

  @TempDir private Path root;

  private TaskState task;
  private HandBackGate gate;

  @BeforeEach
  void taskInProgress() {
    StateService state = stateService().withRoot(root).build();
    task = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
    state.putTask("ABC-1", task);
    gate = new HandBackGate(state, due, protectedPaths, parts, mock(JagtDeliveries.class));
  }

  @Test
  void refusesHandBackWhatTheWorktreeSaysIsOwed() {
    when(due.invalid(any())).thenReturn(Optional.empty());
    when(due.owed(any(), any()))
        .thenReturn(Optional.of("write task_notes.md before handing the round back"));
    Optional<Reported> handBack =
        new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of())
            .accepted(MessageContext.NONE);

    assertThatThrownBy(() -> gate.admit(handBack, "ABC-1"))
        .isInstanceOfSatisfying(
            Refusal.class, refusal -> assertThat(refusal.code()).isEqualTo(Refusal.Code.STATE))
        .hasMessage("write task_notes.md before handing the round back");
  }

  @Test
  void asksTheSessionToFixHandBackWhoseNotesAreInvalidRatherThanRefusingItForGood() {
    when(due.invalid(any())).thenReturn(Optional.of("task_notes.md names the model 'gpt'"));
    Optional<Reported> handBack =
        new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of())
            .accepted(MessageContext.NONE);

    assertThatThrownBy(() -> gate.admit(handBack, "ABC-1"))
        .isNotInstanceOf(Refusal.class)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("task_notes.md names the model 'gpt'");
  }

  @Test
  void admitsHandBackWhoseNotesAreInOrderAndNamesTheTask() {
    when(due.invalid(any())).thenReturn(Optional.empty());
    when(due.owed(any(), any())).thenReturn(Optional.empty());
    Optional<Reported> handBack =
        new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of())
            .accepted(MessageContext.NONE);

    assertThat(gate.admit(handBack, "ABC-1")).contains(task);
  }

  @Test
  void asksNoNotesOfReportTheMasterDoesNotRead() {
    Optional<Reported> working =
        new AgentStatusMessage("IN_PROGRESS", "still going", null, null, Map.of())
            .accepted(MessageContext.NONE);

    assertThat(gate.admit(working, "ABC-1")).isEmpty();
    verifyNoInteractions(due);
  }

  @Test
  void asksNoNotesOfPlan() {
    Optional<Reported> plan =
        new AgentStatusMessage("PLAN_PENDING", "plan ready", null, null, Map.of())
            .accepted(MessageContext.NONE);

    assertThat(gate.admit(plan, "ABC-1")).isEmpty();
    verifyNoInteractions(due);
  }

  @Test
  void looksForProtectedPathInHandBackOnceItLanded() {

    gate.landed("ABC-1", task);

    verify(protectedPaths).stopIfChanged("ABC-1", task);
  }
}
