package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;

import dev.jagt.orchestrator.job.tracker.IntakeHistory;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.service.task.FinishedTasks;
import java.nio.file.Path;
import lombok.With;

@With
public record TestIntakeHistoryBuilder(Path root) {

  public static TestIntakeHistoryBuilder intakeHistory() {
    return new TestIntakeHistoryBuilder(Path.of("/state"));
  }

  public IntakeHistory build(
      StateService stateService, FinishedTasks finished, Notifications notifications) {
    return new IntakeHistory(
        stateService,
        finished,
        notifications,
        orchestratorPaths().withRoot(root).build().markerPaths());
  }
}
