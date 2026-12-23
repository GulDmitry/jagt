package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.service.HandBackDue;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OwnStatusReportsTest {

  private final AgentStatusReports statusReports = mock(AgentStatusReports.class);
  private final MessageContexts contexts = mock(MessageContexts.class);
  private final HandBackDue due = mock(HandBackDue.class);
  private final ReplyDoor door = mock(ReplyDoor.class);
  private final ReportEffects effects = mock(ReportEffects.class);
  private final ProtectedHandBack protectedPaths = mock(ProtectedHandBack.class);

  @TempDir private Path root;

  private StateService state;

  @BeforeEach
  void wire() {
    state = stateService().withRoot(root).build();
  }

  @Test
  void refusesSessionsHandBackWhatTheWorktreeSaysIsOwed() {

    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    when(contexts.contextFor("ABC-1")).thenReturn(MessageContext.NONE);
    when(due.invalid(any())).thenReturn(Optional.empty());
    when(due.owed(any(), any()))
        .thenReturn(Optional.of("write task_notes.md before handing the round back"));
    OwnStatusReports reports =
        new OwnStatusReports(
            state,
            due,
            statusReports,
            contexts,
            new ReportFollowUps(door, effects, protectedPaths));
    AgentStatusMessage handBack =
        new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of());

    assertThatThrownBy(() -> reports.report(handBack, "ABC-1"))
        .isInstanceOfSatisfying(
            Refusal.class, refusal -> assertThat(refusal.code()).isEqualTo(Refusal.Code.STATE))
        .hasMessage("write task_notes.md before handing the round back");
  }

  @Test
  void asksTheSessionToFixHandBackWhoseNotesAreInvalidRatherThanRefusingItForGood() {

    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    when(contexts.contextFor("ABC-1")).thenReturn(MessageContext.NONE);
    when(due.invalid(any())).thenReturn(Optional.of("task_notes.md names the model 'gpt'"));
    OwnStatusReports reports =
        new OwnStatusReports(
            state,
            due,
            statusReports,
            contexts,
            new ReportFollowUps(door, effects, protectedPaths));
    AgentStatusMessage handBack =
        new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of());

    assertThatThrownBy(() -> reports.report(handBack, "ABC-1"))
        .isNotInstanceOf(Refusal.class)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("task_notes.md names the model 'gpt'");
  }

  @Test
  void tellsTheEffectsTheLinksTheSessionReported() {

    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .repos(List.of(new TaskRepo("proj", root.toString(), "git@host:team/proj.git", null)))
            .build());
    when(contexts.contextFor("ABC-1")).thenReturn(MessageContext.NONE);
    OwnStatusReports reports =
        new OwnStatusReports(
            state,
            due,
            statusReports,
            contexts,
            new ReportFollowUps(door, effects, protectedPaths));

    reports.report(
        new AgentStatusMessage(
            "CI_POLLING", "shipped", null, "https://host/other/proj/-/merge_requests/9", Map.of()),
        "ABC-1");

    verify(effects).linked(any(), any());
  }

  @Test
  void asksNoNotesOfReportTheMasterDoesNotRead() {

    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    when(contexts.contextFor("ABC-1")).thenReturn(MessageContext.NONE);
    AgentStatusMessage working =
        new AgentStatusMessage("IN_PROGRESS", "still going", null, null, Map.of());
    when(statusReports.report(working, "ABC-1")).thenReturn("Task ABC-1 -> IN_PROGRESS");
    OwnStatusReports reports =
        new OwnStatusReports(
            state,
            due,
            statusReports,
            contexts,
            new ReportFollowUps(door, effects, protectedPaths));

    reports.report(working, "ABC-1");

    verifyNoInteractions(due);
  }

  @Test
  void looksForAProtectedPathInAHandBackOnceItLanded() {

    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    when(contexts.contextFor("ABC-1")).thenReturn(MessageContext.NONE);
    OwnStatusReports reports =
        new OwnStatusReports(
            state,
            due,
            statusReports,
            contexts,
            new ReportFollowUps(door, effects, protectedPaths));

    reports.report(new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of()), "ABC-1");

    verify(protectedPaths).stopIfChanged(eq("ABC-1"), any());
  }

  @Test
  void looksForNoProtectedPathInAReportThatHandsNothingBack() {

    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    when(contexts.contextFor("ABC-1")).thenReturn(MessageContext.NONE);
    OwnStatusReports reports =
        new OwnStatusReports(
            state,
            due,
            statusReports,
            contexts,
            new ReportFollowUps(door, effects, protectedPaths));

    reports.report(
        new AgentStatusMessage("IN_PROGRESS", "still going", null, null, Map.of()), "ABC-1");

    verifyNoInteractions(protectedPaths);
  }

  @Test
  void passesPlanThroughWithoutAskingForNotes() {

    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    when(contexts.contextFor("ABC-1")).thenReturn(MessageContext.NONE);
    AgentStatusMessage plan =
        new AgentStatusMessage("PLAN_PENDING", "plan ready", null, null, Map.of());
    when(statusReports.report(plan, "ABC-1")).thenReturn("Task ABC-1 -> PLAN_PENDING");
    OwnStatusReports reports =
        new OwnStatusReports(
            state,
            due,
            statusReports,
            contexts,
            new ReportFollowUps(door, effects, protectedPaths));

    String answer = reports.report(plan, "ABC-1");

    assertThat(answer).isEqualTo("Task ABC-1 -> PLAN_PENDING");
    verify(effects).after(plan, "ABC-1");
  }
}
