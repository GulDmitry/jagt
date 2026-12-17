package dev.jagt.orchestrator.service.plan;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.turn.ActionOrigin;

public record TestTrackerPlanTaskBuilder() {

  public static TestTrackerPlanTaskBuilder trackerPlanTask() {
    return new TestTrackerPlanTaskBuilder();
  }

  public TaskState build() {
    return TaskStateBuilder.of("proj", "/wt", TaskStatus.PLAN_PENDING)
        .ticket(tb -> tb.openedBy(ActionOrigin.TRACKER))
        .gate(gb -> gb.planGate(PlanGate.CLOSED))
        .build();
  }
}
