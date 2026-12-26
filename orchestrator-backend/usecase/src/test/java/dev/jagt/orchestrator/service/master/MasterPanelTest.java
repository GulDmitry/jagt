package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.round.UnansweredFindings;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Writing;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MasterPanelTest {

  @TempDir private Path worktree;

  private final RoundSources sources = mock(RoundSources.class, RETURNS_DEEP_STUBS);

  private final PanelPlan planning = mock(PanelPlan.class);
  private final UnansweredFindings findings = mock(UnansweredFindings.class);
  private final ConfigFile.ArbiterConfig act =
      new ConfigFile.ArbiterConfig("act", null, null, null, null);

  private StateService state;
  private MasterPanel panel;

  @BeforeEach
  void wirePanel() {
    state = stateService().withRoot(worktree).build();
    panel =
        new MasterPanel(mock(PanelReview.class), planning, sources, new TurnMarks(state), findings);
  }

  @ParameterizedTest
  @CsvSource({"PLAN_PENDING, true", "REVIEW_PENDING, false"})
  void holdsOnlyPlanBackByTheQuestionAskedOfIt(TaskStatus status, boolean held) {
    TaskState task = TaskStateBuilder.of("proj", worktree.toString(), status).build();
    when(sources.fingerprints().planAsked("ABC-1", task)).thenReturn(true);

    boolean planAsked = panel.planAsked("ABC-1", task);

    assertThat(planAsked).isEqualTo(held);
  }

  @Test
  void isPreShipPendingWhileTheFindingsAwaitAnAnswerOrTheChangeIsUnread() {
    when(findings.awaiting("ABC-1")).thenReturn(Optional.of("the change is unread"));

    assertThat(panel.preShipPending("ABC-1")).isTrue();
  }

  @Test
  void isNotPreShipPendingWhereNothingAwaits() {
    when(findings.awaiting("ABC-1")).thenReturn(Optional.empty());

    assertThat(panel.preShipPending("ABC-1")).isFalse();
  }

  @Test
  void asksPlanReviewOnceMoreWhereTheFirstWroteNoVerdict() {
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.PLAN_PENDING).build());
    when(planning.plan(eq("ABC-1"), any(), any())).thenReturn(new Writing.Unwritten("no verdict"));

    Writing written = panel.plan("ABC-1", state.task("ABC-1").orElseThrow(), act);

    TaskState after = state.task("ABC-1").orElseThrow();
    assertThat(written).isEqualTo(new Writing.Unwritten("no verdict"));
    assertThat(after.work().arbiterOrNone().left()).isEmpty();
    assertThat(panel.planAsked("ABC-1", after)).isFalse();
  }

  @Test
  @Tag("scenario:unattended-work/a-task-moved-on-while-a-job-read-it")
  void marksNoPlanReviewUnwrittenWhereDoneRemovedTheWorktree() {
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.PLAN_PENDING).build());
    when(planning.plan(eq("ABC-1"), any(), any()))
        .thenReturn(new Writing.Gone("worktree /removed"));
    panel.plan("ABC-1", state.task("ABC-1").orElseThrow(), act);

    Writing written = panel.plan("ABC-1", state.task("ABC-1").orElseThrow(), act);

    TaskState after = state.task("ABC-1").orElseThrow();
    assertThat(written).isEqualTo(new Writing.Gone("worktree /removed"));
    assertThat(after.work().arbiterOrNone().left()).isEmpty();
    assertThat(after.work().turnOrNone().mark("plan-review-unwritten")).isNull();
  }

  @Test
  void leavesPlanToTheHumanWhereTheSecondReviewWroteNoVerdictEither() {
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.PLAN_PENDING).build());
    when(planning.plan(eq("ABC-1"), any(), any())).thenReturn(new Writing.Unwritten("no verdict"));
    panel.plan("ABC-1", state.task("ABC-1").orElseThrow(), act);

    panel.plan("ABC-1", state.task("ABC-1").orElseThrow(), act);

    TaskState after = state.task("ABC-1").orElseThrow();
    assertThat(after.work().arbiterOrNone().left()).isEqualTo("plan review unwritten");
    assertThat(panel.planAsked("ABC-1", after)).isTrue();
  }

  @Test
  void leavesNothingWhereTheReviewWroteItsVerdict() {
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.PLAN_PENDING).build());
    when(planning.plan(eq("ABC-1"), any(), any())).thenReturn(new Writing.Written());

    Writing written = panel.plan("ABC-1", state.task("ABC-1").orElseThrow(), act);

    assertThat(written).isEqualTo(new Writing.Written());
    assertThat(state.task("ABC-1").orElseThrow().work().arbiterOrNone().left()).isEmpty();
  }
}
