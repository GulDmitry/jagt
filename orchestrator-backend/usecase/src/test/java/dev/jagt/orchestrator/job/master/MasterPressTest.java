package dev.jagt.orchestrator.job.master;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Pressed;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterPressTest {

  private final CommandService commands = mock(CommandService.class);
  private final HumanPaths humanPaths = mock(HumanPaths.class);
  private final TaskStops stops = mock(TaskStops.class);

  @TempDir private Path root;

  private StateService state;
  private MasterPress press;

  @BeforeEach
  void masterPressOverAnEmptyState() {
    state = stateService().withRoot(root).build();
    when(commands.press(anyString(), any(), any()))
        .thenReturn(new Pressed("done", Outcome.Kind.OK));
    press = new MasterPress(commands, humanPaths, stops, new TurnMarks(state));
  }

  @Nested
  class PressDecisions {
    @Test
    void pressesTheVerbWhereTheTaskTouchedNoPathKeptForTheHuman() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED).build();
      when(stops.moveDue("ABC-1")).thenReturn(true);
      when(humanPaths.touched(task)).thenReturn(Optional.empty());

      boolean pressed = press.press("ABC-1", task, TaskAction.DEPLOY);

      assertThat(pressed).isTrue();
      verify(commands).press("ABC-1", TaskAction.DEPLOY, null);
    }

    @Test
    void leavesTheVerbToTheHumanWhereTheTaskTouchedPathKeptForThem() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED).build();
      when(humanPaths.touched(task)).thenReturn(Optional.of("demo/src/auth/Login.java"));

      boolean pressed = press.press("ABC-1", task, TaskAction.DEPLOY);

      assertThat(pressed).isFalse();
      verify(commands, never()).press(anyString(), any(), any());
    }

    @Test
    void refusesPressWhereTheTaskMadeTooManyUnattendedMovesInTheHour() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED).build();
      when(humanPaths.touched(task)).thenReturn(Optional.empty());
      when(stops.moveDue("ABC-1")).thenReturn(false);

      boolean pressed = press.press("ABC-1", task, TaskAction.DEPLOY);

      assertThat(pressed).isFalse();
      verify(commands, never()).press(anyString(), any(), any());
    }

    @Test
    void pressesVerbNoPathCanKeepWithoutAskingWhatTheTaskTouched() {
      when(stops.moveDue("ABC-1")).thenReturn(true);

      press.execute("ABC-1", TaskAction.ADD_REPO);

      verify(commands).press("ABC-1", TaskAction.ADD_REPO, null);
      verifyNoInteractions(humanPaths);
    }
  }

  @Nested
  class StepLeftToHuman {
    @Test
    void marksTheStepLeftToTheHumanWithThePathThatKeptItFromTheMaster() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED).build();
      state.putTask("ABC-1", task);
      when(humanPaths.touched(task)).thenReturn(Optional.of("demo/src/auth/Login.java"));

      press.press("ABC-1", task, TaskAction.DEPLOY);

      assertThat(state.task("ABC-1").orElseThrow().work().arbiterOrNone().left())
          .isEqualTo("deploy demo/src/auth/Login.java");
    }

    @Test
    void replacesTheStepLeftWithTheOneLeftNow() {
      TaskState task =
          TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED)
              .work(wb -> wb.master(Master.defaults().withLeft("deploy demo/src/old/Old.java")))
              .build();
      state.putTask("ABC-1", task);
      when(humanPaths.touched(task)).thenReturn(Optional.of("demo/src/auth/Login.java"));

      press.press("ABC-1", task, TaskAction.DEPLOY);

      var left = state.task("ABC-1").orElseThrow().work().arbiterOrNone().left();

      assertThat(left).isEqualTo("deploy demo/src/auth/Login.java");
    }

    @Test
    void forgetsTheStepLeftOnceTheVerbIsPressed() {
      TaskState task =
          TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED)
              .work(wb -> wb.master(Master.defaults().withLeft("deploy demo/src/old/Old.java")))
              .build();
      state.putTask("ABC-1", task);
      when(stops.moveDue("ABC-1")).thenReturn(true);
      when(humanPaths.touched(task)).thenReturn(Optional.empty());

      press.press("ABC-1", task, TaskAction.DEPLOY);

      assertThat(state.task("ABC-1").orElseThrow().work().arbiterOrNone().left()).isEmpty();
    }
  }

  @Nested
  class OutcomesAndLifts {
    @Test
    void takesRefusedDeployAsAnOutcomeNotFault() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED).build();
      when(stops.moveDue("ABC-1")).thenReturn(true);
      when(humanPaths.touched(task)).thenReturn(Optional.empty());
      doThrow(new IllegalStateException("Nothing to deploy"))
          .when(commands)
          .press("ABC-1", TaskAction.DEPLOY, null);

      boolean pressed = press.press("ABC-1", task, TaskAction.DEPLOY);

      assertThat(pressed).isFalse();
    }

    @Test
    void liftsStopWithoutAskingWhetherMoveIsDueForTaskThatIsStopped() {
      boolean lifted = press.lift("ABC-1");

      assertThat(lifted).isTrue();
      verify(commands).press("ABC-1", TaskAction.LIFT, null);
      verifyNoInteractions(stops);
    }

    @Test
    void reportsLiftTheDoorRefusedAsNotMade() {
      doThrow(new IllegalStateException("not stopped"))
          .when(commands)
          .press("ABC-1", TaskAction.LIFT, null);

      boolean lifted = press.lift("ABC-1");

      assertThat(lifted).isFalse();
    }
  }
}
