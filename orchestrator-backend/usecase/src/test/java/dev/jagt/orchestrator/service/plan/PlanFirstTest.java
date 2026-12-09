package dev.jagt.orchestrator.service.plan;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class PlanFirstTest {

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/wt/src/Foo.java",
        "/wt/task_context.md",
        "/wt/sub/plan.md",
        "/elsewhere/plan.md"
      })
  void refusesWriteToAnythingButThePlanningFilesWhileThePlanIsNotApproved(String file) {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .gate(gb -> gb.planGate(PlanGate.REQUIRED))
            .build();

    assertThat(PlanFirst.refusal(task, file))
        .hasValueSatisfying(reason ->
            assertThat(reason).startsWith("jagt refuses").contains("plan first", "plan.md"));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/wt/plan.md",
        "/wt/task_visual.md",
        "/wt/task_notes.md",
        "plan.md",
        "/wt/x/../plan.md"
      })
  void letsTheFilesThatMakeThePlanThrough(String file) {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .gate(gb -> gb.planGate(PlanGate.CLOSED))
            .build();

    assertThat(PlanFirst.refusal(task, file)).isEmpty();
  }

  @Test
  void letsEveryWriteThroughOnceThePlanIsApproved() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .gate(gb -> gb.planGate(PlanGate.OPEN))
            .build();

    assertThat(PlanFirst.refusal(task, "/wt/src/Foo.java")).isEmpty();
  }

  @ParameterizedTest
  @EnumSource(
      value = PlanGate.class,
      names = {"CLOSED", "REQUIRED"})
  void refusesWriteWhicheverWayTheGateWasClosed(PlanGate gate) {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .gate(gb -> gb.planGate(gate))
            .build();

    assertThat(PlanFirst.refusal(task, "/wt/src/Foo.java")).isPresent();
  }
}
