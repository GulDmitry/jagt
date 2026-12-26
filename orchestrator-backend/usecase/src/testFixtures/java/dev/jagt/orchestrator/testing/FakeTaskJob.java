package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.task.TaskState;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

public final class FakeTaskJob implements TaskJob {

  private final Watch watch;
  private final Map<String, JobOutcome> outcomes;
  private final List<String> handed = new ArrayList<>();

  public FakeTaskJob(Watch watch) {
    this(watch, Map.of());
  }

  public FakeTaskJob(Watch watch, Map<String, JobOutcome> outcomes) {
    this.watch = watch;
    this.outcomes = outcomes;
  }

  public List<String> handed() {
    return List.copyOf(handed);
  }

  @Override
  public Watch watch() {
    return watch;
  }

  @Override
  public JobOutcome run(String taskId, TaskState task) {
    handed.add(taskId);
    return outcomes.getOrDefault(taskId, JobOutcome.ran());
  }

  @Override
  public String id() {
    return "fake-task-job";
  }

  @Override
  public String describe() {
    return "records the ids it is handed";
  }

  @Override
  public @Nullable Duration every() {
    return null;
  }
}
