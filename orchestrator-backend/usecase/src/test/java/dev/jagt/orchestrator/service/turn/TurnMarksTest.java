package dev.jagt.orchestrator.service.turn;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.role.MasterPhase;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.StatusChange;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TurnMarksTest {

  @TempDir private Path root;

  private StateService state;
  private TurnMarks marks;

  @BeforeEach
  void marksOverTheTempState() {
    state = stateService().withRoot(root).build();
    marks = new TurnMarks(state);
  }

  @Test
  void leavesTheStepToTheHumanWhereTheMasterOfferedItInsteadOfPressingIt() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
            .work(wb -> wb.master(Master.defaults().withLeft("deploy src/Login.java")))
            .build();

    assertThat(MasterPhase.of(task)).isEqualTo(MasterPhase.LEFT);
  }

  @Test
  void leavesQuestionToTheHumanOnceTheMasterGaveItNoUsableAnswer() {
    TaskState asking =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.report(AgentReport.QUESTION).message("which cache"))
            .build();
    TaskState unanswered =
        asking.withWork(
            w -> w.withMaster(Master.defaults().withUnanswered(TurnMarks.asked(asking))));

    assertThat(MasterPhase.of(unanswered)).isEqualTo(MasterPhase.LEFT);
  }

  @Test
  void leavesQuestionToTheMasterBeforeItHasFailedToAnswerIt() {
    TaskState asking =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.report(AgentReport.QUESTION).message("which cache"))
            .build();

    assertThat(MasterPhase.of(asking)).isEqualTo(MasterPhase.STANDS_IN);
  }

  @Test
  void leavesAnotherQuestionToTheMasterThanTheOneItFailedToAnswer() {
    TaskState asking =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.report(AgentReport.QUESTION).message("which cache"))
            .work(wb -> wb.master(Master.defaults().withUnanswered(Turn.digestOf("which queue"))))
            .build();

    assertThat(MasterPhase.of(asking)).isEqualTo(MasterPhase.STANDS_IN);
  }

  @Test
  void leavesMarkedAnswerToTheMasterWhereTheTaskIsNotAsking() {
    TaskState working =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.message("which cache"))
            .work(wb -> wb.master(Master.defaults().withUnanswered(Turn.digestOf("which cache"))))
            .build();

    assertThat(MasterPhase.of(working)).isEqualTo(MasterPhase.STANDS_IN);
  }

  @Test
  void leavesDeployTheMasterPressedToTheHumanWhileTheTaskStillWaitsForIt() {
    TaskState deployed =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED)
            .standing(sb -> sb.lastActiveAt(7))
            .build();
    TaskState pressed =
        deployed.withWork(w ->
            w.withMaster(
                Master.defaults()
                    .withPressedDeploy(String.valueOf(deployed.standing().statusSince()))));

    assertThat(MasterPhase.of(pressed)).isEqualTo(MasterPhase.LEFT);
    assertThat(MasterPhase.of(deployed)).isEqualTo(MasterPhase.STANDS_IN);
  }

  @Test
  void keepsTheShippedTreeOnTheShipAsItsDigest() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.SHIPPING)
            .standing(sb -> sb.history(List.of(new StatusChange(TaskStatus.SHIPPING, 1_000, null))))
            .build());

    marks.shippedOn("ABC-42", "tree-1;");

    assertThat(state.task("ABC-42").orElseThrow().standing().history().getLast().tree())
        .isEqualTo("23189593ac33d3bc37d365b9805c4c248103ce3d9980acdee9801672208b9a44");
  }

  @Test
  void setsAndClearsMarkOnTheTasksTurn() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
            .standing(sb -> sb.message("which cache"))
            .build());
    marks.left("ABC-42", "deploy src/Login.java");
    String left = state.task("ABC-42").orElseThrow().work().arbiterOrNone().left();
    marks.took("ABC-42");

    assertThat(left).isEqualTo("deploy src/Login.java");
    assertThat(state.task("ABC-42").orElseThrow().work().arbiterOrNone().left()).isEmpty();
  }
}
