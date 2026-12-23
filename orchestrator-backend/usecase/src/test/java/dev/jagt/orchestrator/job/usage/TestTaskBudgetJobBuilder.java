package dev.jagt.orchestrator.job.usage;

import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;

import dev.jagt.orchestrator.config.UsageLimitsProperties;
import dev.jagt.orchestrator.service.StateService;
import java.nio.file.Path;
import java.time.Clock;
import lombok.With;

@With
public record TestTaskBudgetJobBuilder(Path root, UsageLimitsProperties.PerTask perTask) {

  public static TestTaskBudgetJobBuilder taskBudgetJob() {
    return new TestTaskBudgetJobBuilder(Path.of("/state"), UsageLimitsProperties.PerTask.unset());
  }

  public TaskBudgetJob build(StateService state, Clock clock) {
    return new TaskBudgetJob(
        UsageLimitsProperties.defaults().withPerTask(perTask),
        taskStops().withRoot(root).build(state, clock),
        clock);
  }
}
