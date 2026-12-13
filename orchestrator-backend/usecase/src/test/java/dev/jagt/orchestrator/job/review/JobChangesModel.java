package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Conflict.Progress;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.attribute.FileTime;
import java.util.List;

final class JobChangesModel {

  private final JobTimelineModel timeline;
  private final JobStageModel stage;
  private final FakeClock clock;

  JobChangesModel(JobTimelineModel timeline, JobStageModel stage, FakeClock clock) {
    this.timeline = timeline;
    this.stage = stage;
    this.clock = clock;
  }

  TaskState conflictOpened(StateService state, TaskState task) {
    return state
        .reducer()
        .deploys()
        .deployStepped(
            state
                .reducer()
                .deploys()
                .deployStepped(
                    task,
                    new DeployStep.Opened(List.of(Deployment.Target.of("web", "dev"))),
                    clock.millis()),
            new DeployStep.Conflicted("web", Deployment.Cause.MERGE),
            clock.millis());
  }

  void askAfterStart(StateService state) {
    if (timeline.firstRestartAsk()) {
      timeline.getJobs().restartAsk().runOn(state.tasks());
    }
  }

  void handConflict(StateService state) {
    if (state
        .task("ABC-3")
        .flatMap(task -> task.work().currentConflict(task.standing()))
        .isPresent()) {
      timeline
          .getJobs()
          .conflicts()
          .waits(
              "ABC-3",
              stage.root().resolve("wt3"),
              new Progress(1, 0, "edit" + timeline.getEdits()));
    }
  }

  void handedBack(StateService state) {
    try {
      Files.writeString(
          stage.root().resolve("wt5").resolve(Artifact.NOTES.fileName()),
          "round " + timeline.getVersion());
    } catch (IOException e) {
      throw new UncheckedIOException("cannot write the notes under " + stage.root(), e);
    }
    state.updateTask(
        "ABC-5",
        task ->
            state
                .reducer()
                .turns()
                .relayed(task, "round", "back" + timeline.getVersion(), "", clock.millis()));
  }

  void touchSessionLog() {
    try {
      Files.setLastModifiedTime(stage.sessionLog(), FileTime.fromMillis(clock.millis() + 1_000));
    } catch (IOException e) {
      throw new UncheckedIOException("cannot touch " + stage.sessionLog(), e);
    }
  }

  void openTurn(StateService state) {
    state.updateTask(
        "ABC-4",
        task ->
            state
                .reducer()
                .turns()
                .relayed(task, "working", "round" + timeline.getStarts(), "", clock.millis()));
  }

  void worked(StateService state) {
    state.updateTask(
        "ABC-3",
        task ->
            state
                .reducer()
                .deploys()
                .deployStepped(task, new DeployStep.Fixed("web", "sha"), clock.millis()));
  }
}
