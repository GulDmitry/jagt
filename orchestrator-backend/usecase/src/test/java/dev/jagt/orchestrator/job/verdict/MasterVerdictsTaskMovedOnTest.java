package dev.jagt.orchestrator.job.verdict;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.service.master.RoleFinding;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class MasterVerdictsTaskMovedOnTest {

  @TempDir private Path root;

  private FakeMasterVerdictWorld world;

  @BeforeEach
  void setUp() throws Exception {
    world = new FakeMasterVerdictWorld(root);
  }

  @ParameterizedTest
  @EnumSource(
      value = ReviewKind.class,
      names = {"NOT_READY", "QUESTION"})
  void dropsVerdictOfTaskTheHumanShippedWhileTheMasterRead(ReviewKind kind) throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());
    world
        .getState()
        .updateTask(
            "ABC-1",
            live ->
                live.withStatus(TaskStatus.SHIPPING, null, 6_000)
                    .withWork(
                        w -> w.withTurn(new Turn("ship", 6, "d", 6_000, Map.of(), List.of()))));
    MasterVerdict verdict =
        new MasterVerdict(
            kind,
            List.of(
                new RoleFinding(
                    "developer",
                    new Finding(
                        "Foo.java", "the guard is inverted", "", "blocking", "", "behaviour"))),
            List.of(),
            List.of("override the gate?"),
            0,
            "");

    assertThatThrownBy(() ->
            world.getVerdicts().act("ABC-1", world.getReviewPending(), verdict, world.getActing()))
        .isInstanceOf(TaskMovedOn.class);

    verify(world.getSessions(), never()).writeTaskContext(anyString(), anyString());
    assertThat(world.getState().task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.SHIPPING);
  }

  @Test
  void putsTheTaskBackLeavingItsSilenceToTheRowWhenTheSessionCouldNotBeTold() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());
    when(world.getSessions().writeTaskContext(eq("ABC-1"), anyString()))
        .thenThrow(new PortFailure("no window"));

    assertThatThrownBy(() ->
            world
                .getVerdicts()
                .act(
                    "ABC-1",
                    world.getReviewPending(),
                    world.getGuardFlipEarly(),
                    world.getActing()))
        .isInstanceOf(IllegalStateException.class);

    assertThat(world.getState().task("ABC-1").orElseThrow())
        .returns(TaskStatus.REVIEW_PENDING, taskState -> taskState.standing().status())
        .returns(false, taskState -> taskState.work().stopped());
  }

  @Test
  void leavesTaskThatMovedOnWhenTheSessionCouldNotBeTold() throws Exception {
    Turn shipTurn = new Turn("ship", 9, "d", 7_000, Map.of(), List.of());
    world.getState().putTask("ABC-1", world.getReviewPending());
    when(world.getSessions().writeTaskContext(eq("ABC-1"), anyString()))
        .thenAnswer(_ -> {
          world
              .getState()
              .updateTask(
                  "ABC-1",
                  live ->
                      live.withStatus(TaskStatus.SHIPPING, null, 7_000)
                          .withWork(w -> w.withTurn(shipTurn)));
          throw new PortFailure("no window");
        });

    assertThatThrownBy(() ->
            world
                .getVerdicts()
                .act(
                    "ABC-1",
                    world.getReviewPending(),
                    world.getGuardFlipEarly(),
                    world.getActing()))
        .isInstanceOf(IllegalStateException.class);

    assertThat(world.getState().task("ABC-1").orElseThrow())
        .returns(TaskStatus.SHIPPING, taskState -> taskState.standing().status())
        .returns(false, taskState -> taskState.work().stopped());
  }

  @Test
  void countsNoRoundForVerdictDroppedBecauseTheTaskMovedOn() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());
    world
        .getState()
        .updateTask(
            "ABC-1",
            live ->
                live.withStatus(TaskStatus.SHIPPING, null, 6_000)
                    .withWork(work ->
                        work.withTurn(new Turn("ship", 6, "d", 6_000, Map.of(), List.of()))));

    assertThatThrownBy(() ->
            world
                .getVerdicts()
                .act(
                    "ABC-1",
                    world.getReviewPending(),
                    world.getGuardFlipEarly(),
                    world.getActing()))
        .isInstanceOf(TaskMovedOn.class);

    verify(world.getDecisions(), never()).returned(any(), anyLong(), any());
  }

  @ParameterizedTest
  @CsvSource({"NOT_READY,REVIEW_PENDING", "QUESTION,REVIEW_PENDING"})
  void movesNothingOfTaskThatIsGoneFromTheState(ReviewKind kind, TaskStatus status)
      throws Exception {
    TaskState task =
        TaskStateBuilder.of("proj", root.toString(), status).ticket(tb -> tb.alias("a1")).build();

    boolean moved =
        world
            .getVerdicts()
            .act(
                "ABC-1",
                task,
                new MasterVerdict(
                    kind,
                    List.of(
                        new RoleFinding(
                            "developer",
                            new Finding("Foo.java", "wrong", "", "blocking", "", "behaviour"))),
                    List.of(),
                    List.of(),
                    1,
                    ""),
                world.getActing());

    assertThat(moved).isFalse();
  }
}
