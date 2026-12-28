package dev.jagt.orchestrator.service.gate;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.delivery.PushClearance;
import dev.jagt.orchestrator.service.delivery.PushHold;
import dev.jagt.orchestrator.service.worktree.change.ProtectedPaths;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.repo.Remote;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GateRefusalsTest {

  @TempDir private Path root;

  private final ProtectedPaths protectedPaths = mock(ProtectedPaths.class);
  private final PushClearance clearance = mock(PushClearance.class);
  private StateService state;
  private GateRefusals refusals;

  @BeforeEach
  void holdsTaskWithOpenPlanGate() {
    state = stateService().withRoot(root).build();
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    refusals = new GateRefusals(state, new ToolGate(List.of()), protectedPaths, clearance);
  }

  @Test
  @Tag("scenario:git/skipping-the-hook")
  void refusesLineReachingTheBoardAndCountsItOnTheTask() {
    Optional<String> reason =
        refusals.shell("curl localhost:8290/state", "ABC-42", 8290, Remote.ORIGIN);

    assertThat(reason).isPresent();
    assertThat(state.task("ABC-42").orElseThrow().gate().refusals())
        .containsEntry(RefusalKind.SESSION_LINE, 1);
  }

  @Test
  void refusesPushWhereJagtShipsTheTaskAndCountsIt() {
    when(clearance.sessionHold(any())).thenReturn(Optional.of(PushHold.JAGT_SHIPS));

    Optional<String> reason =
        refusals.shell("git push origin ABC-42", "ABC-42", 8290, Remote.ORIGIN);

    assertThat(reason).hasValueSatisfying(why -> assertThat(why).contains("ship.by"));
    assertThat(state.task("ABC-42").orElseThrow().gate().refusals())
        .containsEntry(RefusalKind.SESSION_LINE, 1);
  }

  @Test
  @Tag("scenario:git/skipping-the-hook")
  void refusesPushBeforeVerificationPassedAndCountsIt() {
    when(clearance.sessionHold(any())).thenReturn(Optional.of(PushHold.UNVERIFIED));

    Optional<String> reason =
        refusals.shell("git push origin ABC-42", "ABC-42", 8290, Remote.ORIGIN);

    assertThat(reason).hasValueSatisfying(why -> assertThat(why).contains("REVIEW_PENDING"));
    assertThat(state.task("ABC-42").orElseThrow().gate().refusals())
        .containsEntry(RefusalKind.SESSION_LINE, 1);
  }

  @Test
  void allowsPlainLineAndCountsNothing() {
    Optional<String> reason = refusals.shell("git status", "ABC-42", 8290, Remote.ORIGIN);

    assertThat(reason).isEmpty();
    assertThat(state.task("ABC-42").orElseThrow().gate().refusals()).isEmpty();
  }

  @Test
  void refusesWriteBeforeThePlanIsApprovedAndCountsIt() {
    TaskState planning =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.PLAN_PENDING)
            .gate(gate -> gate.planGate(PlanGate.REQUIRED))
            .build();

    Optional<String> reason = refusals.write("ABC-42", planning, "src/A.java");

    assertThat(reason).hasValueSatisfying(why -> assertThat(why).contains("plan first"));
    assertThat(state.task("ABC-42").orElseThrow().gate().refusals())
        .containsEntry(RefusalKind.PLAN_FIRST, 1);
  }

  @Test
  void refusesWriteToProtectedPathAndCountsIt() {
    TaskState owner = state.task("ABC-42").orElseThrow();
    when(protectedPaths.refusal(owner, "build.gradle")).thenReturn(Optional.of("protected"));

    Optional<String> reason = refusals.write("ABC-42", owner, "build.gradle");

    assertThat(reason).contains("protected");
    assertThat(state.task("ABC-42").orElseThrow().gate().refusals())
        .containsEntry(RefusalKind.PROTECTED_PATH, 1);
  }

  @Test
  void allowsWriteNothingRefusesAndCountsNothing() {
    TaskState owner = state.task("ABC-42").orElseThrow();
    when(protectedPaths.refusal(owner, "src/A.java")).thenReturn(Optional.empty());

    Optional<String> reason = refusals.write("ABC-42", owner, "src/A.java");

    assertThat(reason).isEmpty();
    assertThat(state.task("ABC-42").orElseThrow().gate().refusals()).isEmpty();
  }
}
