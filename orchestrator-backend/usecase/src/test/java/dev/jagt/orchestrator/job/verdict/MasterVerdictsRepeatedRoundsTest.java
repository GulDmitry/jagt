package dev.jagt.orchestrator.job.verdict;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MasterVerdictsRepeatedRoundsTest {

  @TempDir private Path root;

  private FakeMasterVerdictWorld world;

  @BeforeEach
  void setUp() throws Exception {
    world = new FakeMasterVerdictWorld(root);
  }

  @Test
  void relaysFindingAnEarlierRoundMadeMarkedAsRepeat() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());
    world.getDecisions().returned(world.getReviewPending(), 3, List.of(world.getUnguardedDelay()));

    world
        .getVerdicts()
        .act("ABC-1", world.getReviewPending(), world.getUnguardedDelayR7(), world.getActing());

    verify(world.getSessions())
        .writeTaskContext(
            eq("ABC-1"),
            contains(
                "- [acceptance] Foo.java delay — the delay is never pinned (unguarded delay, test)"
                    + " [repeat]"));
  }

  @Test
  void returnsSecondRoundOfRepeatsToTheSessionInsteadOfAskingAnyone() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());
    world.getDecisions().returned(world.getReviewPending(), 3, List.of(world.getUnguardedDelay()));
    world.getDecisions().returned(world.getReviewPending(), 5, List.of(world.getUnguardedDelay()));

    world
        .getVerdicts()
        .act("ABC-1", world.getReviewPending(), world.getUnguardedDelayR7(), world.getActing());

    assertThat(world.getState().task("ABC-1").orElseThrow())
        .returns(AgentReport.PLAIN, taskState -> taskState.standing().report())
        .returns(TaskStatus.IN_PROGRESS, taskState -> taskState.standing().status());
  }

  @Test
  void stopsTheTaskOnFourthRoundRunningThatOnlyRepeatsTheFirst() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());
    world
        .getVerdicts()
        .act(
            "ABC-1",
            world.getState().task("ABC-1").orElseThrow(),
            world.getDelayNeverPinned(),
            world.getActing());
    world
        .getState()
        .updateTask(
            "ABC-1", handedBack -> handedBack.withStatus(TaskStatus.REVIEW_PENDING, "fixed", 1));
    world
        .getVerdicts()
        .act(
            "ABC-1",
            world.getState().task("ABC-1").orElseThrow(),
            world.getStillNeverPinned(),
            world.getActing());
    world
        .getState()
        .updateTask(
            "ABC-1", handedBack -> handedBack.withStatus(TaskStatus.REVIEW_PENDING, "fixed", 2));
    world
        .getVerdicts()
        .act(
            "ABC-1",
            world.getState().task("ABC-1").orElseThrow(),
            world.getNoTestPinsDelay(),
            world.getActing());
    world
        .getState()
        .updateTask(
            "ABC-1", handedBack -> handedBack.withStatus(TaskStatus.REVIEW_PENDING, "fixed", 3));

    boolean moved =
        world
            .getVerdicts()
            .act(
                "ABC-1",
                world.getState().task("ABC-1").orElseThrow(),
                world.getNeverPinnedAgain(),
                world.getActing());

    assertThat(moved).isFalse();
    assertThat(world.getState().task("ABC-1").orElseThrow())
        .extracting(
            taskState -> taskState.standing().report(),
            done -> Objects.requireNonNull(done.work().stop()).trigger())
        .containsExactly(AgentReport.PLAIN, TaskStop.Trigger.ROUNDS);
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource({
    "each session report was reworked,plan 1,plan 2,plan 3,plan 4,true,false",
    "the session reported the same each time,plan 1,plan 1,plan 1,plan 1,false,true"
  })
  void fourthReturnOfTheSameFindingsDependsOnWhatTheSessionReported(
      String situation,
      String first,
      String second,
      String third,
      String fourth,
      boolean moved,
      boolean stopped)
      throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());
    world
        .getState()
        .updateTask(
            "ABC-1",
            handedBack ->
                handedBack
                    .withStatus(TaskStatus.REVIEW_PENDING, "plan", true, 1)
                    .withStanding(s -> s.withLastChangeOrigin(ActionOrigin.MCP))
                    .withStanding(s -> s.withLastChangeWhy(first)));
    world
        .getVerdicts()
        .act(
            "ABC-1",
            world.getState().task("ABC-1").orElseThrow(),
            world.getDelayNeverPinned(),
            world.getActing());
    world
        .getState()
        .updateTask(
            "ABC-1",
            handedBack ->
                handedBack
                    .withStatus(TaskStatus.REVIEW_PENDING, "plan", true, 2)
                    .withStanding(s -> s.withLastChangeOrigin(ActionOrigin.MCP))
                    .withStanding(s -> s.withLastChangeWhy(second)));
    world
        .getVerdicts()
        .act(
            "ABC-1",
            world.getState().task("ABC-1").orElseThrow(),
            world.getStillNeverPinned(),
            world.getActing());
    world
        .getState()
        .updateTask(
            "ABC-1",
            handedBack ->
                handedBack
                    .withStatus(TaskStatus.REVIEW_PENDING, "plan", true, 3)
                    .withStanding(s -> s.withLastChangeOrigin(ActionOrigin.MCP))
                    .withStanding(s -> s.withLastChangeWhy(third)));
    world
        .getVerdicts()
        .act(
            "ABC-1",
            world.getState().task("ABC-1").orElseThrow(),
            world.getNoTestPinsDelay(),
            world.getActing());
    world
        .getState()
        .updateTask(
            "ABC-1",
            handedBack ->
                handedBack
                    .withStatus(TaskStatus.REVIEW_PENDING, "plan", true, 4)
                    .withStanding(s -> s.withLastChangeOrigin(ActionOrigin.MCP))
                    .withStanding(s -> s.withLastChangeWhy(fourth)));

    boolean actual =
        world
            .getVerdicts()
            .act(
                "ABC-1",
                world.getState().task("ABC-1").orElseThrow(),
                world.getNeverPinnedAgain(),
                world.getActing());

    assertThat(actual).isEqualTo(moved);
    assertThat(world.getState().task("ABC-1").orElseThrow().work().stopped()).isEqualTo(stopped);
  }

  @Test
  void stopsTheTaskInsteadOfReturningFourthRoundOfFreshFindingsRunning() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());
    world
        .getVerdicts()
        .act(
            "ABC-1",
            world.getState().task("ABC-1").orElseThrow(),
            world.getCartGuardInverted(),
            world.getActing());
    world
        .getState()
        .updateTask(
            "ABC-1", handedBack -> handedBack.withStatus(TaskStatus.REVIEW_PENDING, "fixed", 1));
    world
        .getVerdicts()
        .act(
            "ABC-1",
            world.getState().task("ABC-1").orElseThrow(),
            world.getOrderGuardFlip(),
            world.getActing());
    world
        .getState()
        .updateTask(
            "ABC-1", handedBack -> handedBack.withStatus(TaskStatus.REVIEW_PENDING, "fixed", 2));
    boolean third =
        world
            .getVerdicts()
            .act(
                "ABC-1",
                world.getState().task("ABC-1").orElseThrow(),
                world.getPaymentGuardFlip(),
                world.getActing());
    boolean stoppedAfterThird = world.getState().task("ABC-1").orElseThrow().work().stopped();
    world
        .getState()
        .updateTask(
            "ABC-1", handedBack -> handedBack.withStatus(TaskStatus.REVIEW_PENDING, "fixed", 3));

    boolean moved =
        world
            .getVerdicts()
            .act(
                "ABC-1",
                world.getState().task("ABC-1").orElseThrow(),
                world.getInvoiceGuardFlip(),
                world.getActing());

    assertThat(third).isTrue();
    assertThat(stoppedAfterThird).isFalse();
    assertThat(moved).isFalse();
    assertThat(world.getState().task("ABC-1").orElseThrow())
        .extracting(
            taskState -> taskState.standing().status(),
            done -> Objects.requireNonNull(done.work().stop()).trigger())
        .containsExactly(TaskStatus.REVIEW_PENDING, TaskStop.Trigger.ROUNDS);
  }
}
