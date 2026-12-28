package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.TestAllowedRepliesBuilder.allowedReplies;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.report.handback.HandBackGate;
import dev.jagt.orchestrator.service.report.reply.RefusedReplies;
import dev.jagt.orchestrator.task.TaskState;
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
  private final HandBackGate handBacks = mock(HandBackGate.class);
  private final ReportEffects effects = mock(ReportEffects.class);

  @TempDir private Path root;

  private StateService state;
  private OwnStatusReports reports;

  @BeforeEach
  void wire() {
    state = stateService().withRoot(root).build();
    reports =
        new OwnStatusReports(
            state,
            handBacks,
            statusReports,
            contexts,
            new ReportFollowUps(
                allowedReplies().withRoot(root).build(state), mock(RefusedReplies.class), effects));
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    when(contexts.contextFor("ABC-1")).thenReturn(MessageContext.NONE);
    when(handBacks.shipped(any(), any())).thenAnswer(call -> call.getArgument(0));
  }

  @Test
  void refusesHandBackTheGateRefuses() {

    when(handBacks.admit(any(), eq("ABC-1")))
        .thenThrow(Refusal.byState("write task_notes.md before handing the round back"));
    AgentStatusMessage handBack =
        new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of());

    assertThatThrownBy(() -> reports.report(handBack, "ABC-1"))
        .isInstanceOf(Refusal.class)
        .hasMessage("write task_notes.md before handing the round back");
    verify(statusReports, never()).report(any(AgentStatusMessage.class), any());
  }

  @Test
  void tellsTheEffectsTheLinksTheSessionReported() {

    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .repos(List.of(new TaskRepo("proj", root.toString(), "git@host:team/proj.git", null)))
            .build());

    reports.report(
        new AgentStatusMessage(
            "CI_POLLING", "shipped", null, "https://host/other/proj/-/merge_requests/9", Map.of()),
        "ABC-1");

    verify(effects).linked(any(), any());
  }

  @Test
  void tellsTheGateWhichHandBackLanded() {

    TaskState task = state.task("ABC-1").orElseThrow();
    when(handBacks.admit(any(), eq("ABC-1"))).thenReturn(Optional.of(task));

    reports.report(new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of()), "ABC-1");

    verify(handBacks).landed("ABC-1", task);
  }

  @Test
  void tellsTheGateNothingLandedForReportThatHandsNothingBack() {

    reports.report(
        new AgentStatusMessage("IN_PROGRESS", "still going", null, null, Map.of()), "ABC-1");

    verify(handBacks, never()).landed(any(), any());
  }

  @Test
  void answersPartHandBackWithoutLandingTheTaskWhileOtherPartsRun() {
    AgentStatusMessage handBack =
        new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of())
            .withRequest(new AgentStatusMessage.Request(null, Map.of(), "p1", Map.of()));
    when(handBacks.partEnded(handBack, "ABC-1")).thenReturn(Optional.of("Part p1 ended"));

    String answer = reports.report(handBack, "ABC-1");

    assertThat(answer).isEqualTo("Part p1 ended");
    verify(statusReports, never()).report(any(AgentStatusMessage.class), any());
    verify(handBacks, never()).admit(any(), any());
  }

  @Test
  void passesPlanThroughWithoutAskingForNotes() {

    AgentStatusMessage plan =
        new AgentStatusMessage("PLAN_PENDING", "plan ready", null, null, Map.of());
    when(statusReports.report(plan, "ABC-1")).thenReturn("Task ABC-1 -> PLAN_PENDING");

    String answer = reports.report(plan, "ABC-1");

    assertThat(answer).isEqualTo("Task ABC-1 -> PLAN_PENDING");
    verify(effects).after(plan, "ABC-1");
  }
}
