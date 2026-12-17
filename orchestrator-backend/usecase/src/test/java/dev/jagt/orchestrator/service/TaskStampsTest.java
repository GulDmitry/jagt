package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import org.junit.jupiter.api.Test;

class TaskStampsTest {

  private final TaskState before = TaskStateBuilder.of("api", "/wt", TaskStatus.NEW).build();

  private final TaskState after = before.withStatus(TaskStatus.IN_PROGRESS, "started", 1_000);

  @Test
  void namesTheAskerOnTheStepJustTaken() {
    TaskState stamped =
        OriginContext.as(ActionOrigin.TRACKER, () -> TaskStamps.stamped(before, after));

    assertThat(stamped.standing().history().getLast().origin()).isEqualTo(ActionOrigin.TRACKER);
  }

  @Test
  void namesTheCheckerRoleOnTheStepJustTaken() {
    TaskState stamped =
        OriginContext.asChecker("acceptance", () -> TaskStamps.stamped(before, after));

    assertThat(stamped.standing().history().getLast().role()).isEqualTo("acceptance");
  }

  @Test
  void signsNoStepWhereNoneWasTaken() {
    TaskState stamped =
        OriginContext.as(ActionOrigin.TRACKER, () -> TaskStamps.stamped(after, after));

    assertThat(stamped.standing().history().getLast().origin()).isNull();
  }
}
