package dev.jagt.orchestrator.job.triage;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.master.ChargedReviews;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

record StopTriagePanelWorldModel(
    ChargedReviews reviews, StopTriagePanel panel, TaskState stopped, StopTriagePanel.Trail trail) {

  static StopTriagePanelWorldModel of(Path root) {
    try {
      Files.createDirectories(root.resolve("roles/triage"));
      Files.writeString(root.resolve("roles/triage/brief.md.dist"), "brief");
    } catch (IOException failure) {
      throw new UncheckedIOException("cannot prepare the triage brief under " + root, failure);
    }
    ChargedReviews reviews = mock(ChargedReviews.class);
    return new StopTriagePanelWorldModel(
        reviews,
        new StopTriagePanel(reviews, orchestratorPaths().withRoot(root).build()),
        TaskStateBuilder.of("proj", "/wt/alpha", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(
                w -> w.withStop(new TaskStop(TaskStop.Trigger.ROUNDS, 0L, "round sent 4 times"))),
        new StopTriagePanel.Trail("10:00 round relayed", "abc1234 Change"));
  }
}
