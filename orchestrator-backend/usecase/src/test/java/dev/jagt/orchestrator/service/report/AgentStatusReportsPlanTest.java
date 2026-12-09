package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.report.TestAgentStatusReportsBuilder.agentStatusReports;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestStateServiceBuilder;
import dev.jagt.orchestrator.service.session.LinkRefusals;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.Holds;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgentStatusReportsPlanTest {

  private final LinkRefusals refusals = mock(LinkRefusals.class);
  private final ConfigService configService = mock(ConfigService.class);

  @TempDir private Path root;

  private StateService state;
  private AgentStatusReports reports;
  private TaskState planning;
  private ThrowingCallable planReport;

  @BeforeEach
  void wireReports() {
    state = TestStateServiceBuilder.stateService().withRoot(root).build();
    reports =
        agentStatusReports().build(state, refusals, mock(WorktreeChanges.class), configService);
    planning = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
    planReport = () -> reports.report(TaskStatus.PLAN_PENDING, "plan ready", "ABC-1");
  }

  @Test
  void refusesPlanWithoutAcceptanceCriteria() throws IOException {
    Files.writeString(root.resolve("plan.md"), "# Plan\n1. change the guide\n");
    state.putTask("ABC-1", planning);
    when(configService.load()).thenReturn(ConfigFile.defaults());

    assertThatThrownBy(planReport)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("## Acceptance criteria");
    assertThat(state.task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.IN_PROGRESS);
  }

  @Test
  void recordsTheProbesPlanDeclaresAsItIsPutUp() throws IOException {
    Files.writeString(
        root.resolve("plan.md"),
        """
        # Plan
        ## Acceptance criteria
        - [here] guide exists
        ```probes
        artifact docs/guide.md
        ```
        """);
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(TaskStatus.PLAN_PENDING, "plan ready", "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().gate().probes())
        .containsExactly(Probe.specified(Probe.Kind.ARTIFACT, List.of("docs/guide.md"), 0));
  }

  @Test
  void refusesPlanWhoseProbesBlockHoldsLineNoProbeReads() throws IOException {
    Files.writeString(
        root.resolve("plan.md"),
        """
        ## Acceptance criteria
        - [here] builds
        ```probes
        command ./gradlew test | tee out.log
        ```
        """);
    state.putTask("ABC-1", planning);
    when(configService.load()).thenReturn(ConfigFile.defaults());

    assertThatThrownBy(planReport)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("| tee out.log");
    assertThat(state.task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.IN_PROGRESS);
  }

  @Test
  void opensThePlanGateWhenAnAutoplanSessionReportsThatTheTaskNeedsNoPlan() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW)
            .gate(gb -> gb.planGate(PlanGate.CLOSED))
            .build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(
        new AgentStatusMessage(
            "IN_PROGRESS", "one file, no contradiction", "no_plan", null, Map.of()),
        "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().gate())
        .returns(PlanGate.OPEN, Holds::planGate)
        .returns(Map.of(), Holds::refusals);
  }

  @Test
  void keepsThePlanGateWhenSessionOpenedInPlanModeReportsThatTheTaskNeedsNoPlan() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW)
            .gate(gb -> gb.planGate(PlanGate.REQUIRED))
            .build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    assertThatThrownBy(() ->
            reports.report(
                new AgentStatusMessage("IN_PROGRESS", "one file", "no_plan", null, Map.of()),
                "ABC-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("outcome");
    assertThat(state.task("ABC-1").orElseThrow().gate().planGate()).isEqualTo(PlanGate.REQUIRED);
  }

  @Test
  void keepsThePlanGateClosedWhereTheTrackerOpenedTheTaskAndItsSessionReportsNoPlan() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW)
            .ticket(tb -> tb.openedBy(ActionOrigin.TRACKER))
            .gate(gb -> gb.planGate(PlanGate.CLOSED))
            .build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    assertThatThrownBy(() ->
            reports.report(
                new AgentStatusMessage("IN_PROGRESS", "one file", "no_plan", null, Map.of()),
                "ABC-1"))
        .isInstanceOf(Refusal.class)
        .extracting(refusal -> ((Refusal) refusal).code())
        .isEqualTo(Refusal.Code.STATE);
    assertThat(state.task("ABC-1").orElseThrow())
        .returns(PlanGate.CLOSED, task -> task.gate().planGate())
        .returns(TaskStatus.NEW, task -> task.standing().status())
        .returns(Map.of(RefusalKind.STATUS_REPORT, 1), task -> task.gate().refusals());
  }
}
