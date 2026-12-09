package dev.jagt.orchestrator.job.verdict;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterVerdictsReadyAndQuestionTest {

  @TempDir private Path root;

  private FakeMasterVerdictWorld world;

  @BeforeEach
  void setUp() throws Exception {
    world = new FakeMasterVerdictWorld(root);
  }

  @Test
  void shipsReadyRoundOnlyWhereHumanSaidTheReviewerStandsInForThem() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());
    when(world.getShip().ship("ABC-1", world.getReviewPending())).thenReturn(true);

    boolean moved =
        world
            .getVerdicts()
            .act("ABC-1", world.getReviewPending(), world.getReady(), world.getActing());

    assertThat(moved).isTrue();
    verify(world.getShip()).ship("ABC-1", world.getReviewPending());
    assertThat(world.getState().task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.REVIEW_PENDING);
  }

  @Test
  void shipsNothingWhereTheHumanKeptThatStep() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());
    var kept = new ConfigFile.ArbiterConfig("act", null, null, List.of("ship"), null);

    boolean moved =
        world.getVerdicts().act("ABC-1", world.getReviewPending(), world.getReady(), kept);

    assertThat(moved).isFalse();
    verify(world.getShip(), never()).ship(anyString(), any());
  }

  @Test
  void leavesReadyRoundForTheHumanWhileTheReviewerOnlyJudges() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());

    boolean moved =
        world
            .getVerdicts()
            .act("ABC-1", world.getReviewPending(), world.getReady(), world.getJudging());

    assertThat(moved).isFalse();
    verify(world.getShip(), never()).ship(anyString(), any());
  }

  @Test
  void movesNothingWhenTheShipWasNotOpened() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());

    boolean moved =
        world
            .getVerdicts()
            .act("ABC-1", world.getReviewPending(), world.getReady(), world.getActing());

    assertThat(moved).isFalse();
  }

  @Test
  void putsTheReviewersQuestionToTheHumanThroughTheSessionThatWaitsOnTheAnswer() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());

    boolean moved =
        world
            .getVerdicts()
            .act(
                "ABC-1",
                world.getReviewPending(),
                new MasterVerdict(
                    ReviewKind.QUESTION,
                    List.of(),
                    List.of(),
                    List.of("Add v3 beside v2, or replace it?"),
                    1,
                    ""),
                world.getActing());

    assertThat(moved).isTrue();
    assertThat(world.getState().task("ABC-1").orElseThrow())
        .returns(TaskStatus.IN_PROGRESS, taskState -> taskState.standing().status())
        .returns(AgentReport.QUESTION, taskState -> taskState.standing().report())
        .returns(
            "reviewer: Add v3 beside v2, or replace it?",
            taskState -> taskState.standing().message());
    verify(world.getShip(), never()).ship(anyString(), any());
  }

  @Test
  void asksTheSameQuestionOnce() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());
    OriginContext.as(
        ActionOrigin.MASTER,
        () ->
            world
                .getRelay()
                .relay(
                    "ABC-1",
                    Step.ASKED_HUMAN,
                    "The reviewer asked the human: Add v3 beside v2, or replace it?",
                    StepRelay.Delivery.CONTEXT,
                    SessionStanding.of(world.getReviewPending())));

    boolean moved =
        world
            .getVerdicts()
            .act(
                "ABC-1",
                world.getState().task("ABC-1").orElseThrow(),
                new MasterVerdict(
                    ReviewKind.QUESTION,
                    List.of(),
                    List.of(),
                    List.of("Add v3 beside v2, or replace it?"),
                    1,
                    ""),
                world.getActing());

    assertThat(moved).isFalse();
    assertThat(world.getState().task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.REVIEW_PENDING);
  }
}
