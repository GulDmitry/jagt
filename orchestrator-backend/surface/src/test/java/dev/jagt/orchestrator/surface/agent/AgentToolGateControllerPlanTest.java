package dev.jagt.orchestrator.surface.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.protocol.ToolCall;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;

class AgentToolGateControllerPlanTest {

  private final ToolGateWorldModel world = ToolGateWorldModel.create();

  @Test
  void refusesSourceFileWriteWhileThePlanIsNotApprovedAndCountsIt() {
    when(world.stateService().findByWorktree("/wt/ABC-1-proj"))
        .thenReturn(
            Optional.of(
                Map.entry(
                    "ABC-1",
                    TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.IN_PROGRESS)
                        .standing(sb -> sb.lastActiveAt(100_000))
                        .gate(gb -> gb.planGate(PlanGate.REQUIRED))
                        .build())));

    var answered =
        world
            .controller()
            .gate(
                "/wt/ABC-1-proj",
                new ToolCall("Write", null, "/wt/ABC-1-proj/src/Foo.java"),
                new MockHttpServletRequest());

    assertThat(answered.getBody()).extractingByKey("denied").asString().contains("plan first");
    ArgumentCaptor<BiFunction<TaskReducer, TaskState, TaskState>> write = ArgumentCaptor.captor();
    verify(world.stateService()).reduce(eq("ABC-1"), write.capture());
    var refusals =
        write
            .getValue()
            .apply(
                world.reducer(), TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build())
            .gate()
            .refusals();
    assertThat(refusals).containsExactly(Map.entry(RefusalKind.PLAN_FIRST, 1));
  }

  @ParameterizedTest
  @ValueSource(strings = {"Edit", "MultiEdit", "Write"})
  void letsThePlanAndTheVisualThroughWhileThePlanIsNotApproved(String tool) {
    when(world.stateService().findByWorktree("/wt/ABC-1-proj"))
        .thenReturn(
            Optional.of(
                Map.entry(
                    "ABC-1",
                    TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.IN_PROGRESS)
                        .gate(gb -> gb.planGate(PlanGate.REQUIRED))
                        .build())));

    var plan =
        world
            .controller()
            .gate(
                "/wt/ABC-1-proj",
                new ToolCall(tool, null, "/wt/ABC-1-proj/plan.md"),
                new MockHttpServletRequest());
    var visual =
        world
            .controller()
            .gate(
                "/wt/ABC-1-proj",
                new ToolCall(tool, null, "/wt/ABC-1-proj/task_visual.md"),
                new MockHttpServletRequest());

    assertThat(plan.getBody()).isNull();
    assertThat(visual.getBody()).isNull();
  }

  @Test
  void refusesNotebookEditWhileThePlanIsNotApproved() {
    when(world.stateService().findByWorktree("/wt/ABC-1-proj"))
        .thenReturn(
            Optional.of(
                Map.entry(
                    "ABC-1",
                    TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.IN_PROGRESS)
                        .gate(gb -> gb.planGate(PlanGate.CLOSED))
                        .build())));

    var answered =
        world
            .controller()
            .gate(
                "/wt/ABC-1-proj",
                new ToolCall("NotebookEdit", null, "/wt/ABC-1-proj/analysis.ipynb"),
                new MockHttpServletRequest());

    assertThat(answered.getBody()).isNotNull();
  }

  @Test
  void letsEveryWriteThroughOnceThePlanIsApproved() {
    when(world.stateService().findByWorktree("/wt/ABC-1-proj"))
        .thenReturn(Optional.of(Map.entry("ABC-1", world.inProgress())));

    var answered =
        world
            .controller()
            .gate(
                "/wt/ABC-1-proj",
                new ToolCall("Edit", null, "/wt/ABC-1-proj/src/Foo.java"),
                new MockHttpServletRequest());

    assertThat(answered.getBody()).isNull();
  }

  @Test
  void refusesNoWriteFromDirectoryNoTaskOwns() {
    when(world.stateService().findByWorktree("/elsewhere")).thenReturn(Optional.empty());

    var answered =
        world
            .controller()
            .gate(
                "/elsewhere",
                new ToolCall("Write", null, "/elsewhere/Foo.java"),
                new MockHttpServletRequest());

    assertThat(answered.getBody()).isNull();
  }

  @Test
  void signsTheSessionUsedToolWhateverTheToolAnswers() {
    TaskState held =
        TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.lastActiveAt(1_000))
            .build();
    when(world.stateService().findByWorktree("/wt/ABC-1-proj"))
        .thenReturn(Optional.of(Map.entry("ABC-1", held)));

    world
        .controller()
        .gate(
            "/wt/ABC-1-proj",
            new ToolCall("Read", null, "/wt/ABC-1-proj/a.txt"),
            new MockHttpServletRequest());

    ArgumentCaptor<BiFunction<TaskReducer, TaskState, TaskState>> write = ArgumentCaptor.captor();
    verify(world.stateService()).reduce(eq("ABC-1"), write.capture());
    assertThat(write.getValue().apply(world.reducer(), held).work().session().movedAt())
        .isEqualTo(100_000);
  }

  @Test
  void signsNothingWhenTheTaskWasActiveSecondsAgo() {
    when(world.stateService().findByWorktree("/wt/ABC-1-proj"))
        .thenReturn(
            Optional.of(
                Map.entry(
                    "ABC-1",
                    TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.IN_PROGRESS)
                        .standing(sb -> sb.lastActiveAt(95_000))
                        .build())));

    world
        .controller()
        .gate(
            "/wt/ABC-1-proj",
            new ToolCall("Read", null, "/wt/ABC-1-proj/a.txt"),
            new MockHttpServletRequest());

    verify(world.stateService(), never()).reduce(any(), any());
  }
}
