package dev.jagt.orchestrator.job.checker;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.Turns;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.Turn;

public record TestTurnHolderBuilder() {

  public static TestTurnHolderBuilder turnHolder() {
    return new TestTurnHolderBuilder();
  }

  public Turn.Holder of(TaskState task) {
    return Turns.next(
        task.standing().status(),
        task.standing().report(),
        StopHold.NONE,
        new Checkers(new TaskChart(Composition.builtIn())).of(task),
        Arbiter.Profile.OFF,
        Facts.defaults());
  }
}
