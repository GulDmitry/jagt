package dev.jagt.orchestrator.job.merged;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.service.repo.MergedRequests;
import dev.jagt.orchestrator.task.TaskState;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Reads again every request git found merged and the host did not, so a reset base or a reverted
 * merge ends it, and records the request a handed-back branch has where none is recorded.
 */
@Service
@RequiredArgsConstructor
public class MergedReadJob implements TaskJob {

  private final MergedRequests merged;
  private final UnrecordedRequests unrecorded;

  @Override
  public String id() {
    return "merged-read";
  }

  @Override
  public String describe() {
    return "read again the requests git found merged, and let ship and auto-review resume where the"
        + " merge is gone; record the request a pushed branch has where none is recorded";
  }

  @Override
  public Duration every() {
    return Duration.ofMinutes(5);
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public Watch watch() {
    return Watch.defaults()
        .withStatuses(status -> !StageStatuses.finished(status))
        .withStops(StopKind.withoutPause());
  }

  @Override
  public JobOutcome run(String taskId, TaskState task) {
    if (foundByGit(task)) {
      merged.refresh(taskId);
    }
    unrecorded.record(taskId, task);
    return JobOutcome.ran();
  }

  private static boolean foundByGit(TaskState task) {
    return task.repos().stream()
        .anyMatch(repo -> repo.hasReviewRequest() && repo.wasMerged() && !repo.wasHostMerged());
  }
}
