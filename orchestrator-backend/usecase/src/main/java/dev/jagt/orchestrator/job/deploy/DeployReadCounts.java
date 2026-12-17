package dev.jagt.orchestrator.job.deploy;

import dev.jagt.orchestrator.flow.DeployReports;
import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.service.stop.StopDoors;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** What a deploy's pipeline reads do to the task: counted unread reads, a stop, a late red. */
@Slf4j
@RequiredArgsConstructor
class DeployReadCounts {

  private final DeployPipelines pipelines;
  private final DeployReports reports;
  private final StopDoors doors;

  /**
   * The read that ends a stop set because the deploy's pipelines could not be read, run while it
   * stands.
   */
  void readStopped(String taskId, TaskState task) {
    if (read(taskId, task).unreadRunning() == 0) {
      doors
          .endings()
          .endOnDeployRead(taskId)
          .ifPresent(stop ->
              log.atInfo()
                  .setMessage("stop voided by read")
                  .addKeyValue("task", taskId)
                  .addKeyValue("trigger", stop.trigger())
                  .log());
    }
  }

  /** The pipelines' reading, its unread reads counted. */
  Counted read(String taskId, TaskState task) {
    DeployPipelines.Reading reading = pipelines.read(taskId, task);
    return new Counted(reading, counted(taskId, task, reading));
  }

  /**
   * A pipeline the host lists after the deploy settled bare is read still: red hands it back, green
   * is the end.
   */
  void readLate(String taskId, TaskState task) {
    DeployPipelines.Reading reading = read(taskId, task).reading();
    switch (reading.kind()) {
      case RED ->
          reports.deployRed(
              taskId, readAt(task), reading.project(), reading.said() + " " + reading.url());
      case GREEN -> markBare(taskId, task, reading.bare());
      default -> {}
    }
  }

  void markBare(String taskId, TaskState task, List<String> bare) {
    if (!bareOf(task).equals(Set.copyOf(bare))) {
      reports.deployBare(taskId, readAt(task), bare);
    }
  }

  static Set<String> bareOf(TaskState task) {
    return task.work().deploymentOrNone().targets().stream()
        .filter(Deployment.Target::isBare)
        .map(Deployment.Target::project)
        .collect(Collectors.toSet());
  }

  static Generation readAt(TaskState task) {
    return Generation.of(Generation.Kind.DEPLOY_COMMIT, task);
  }

  /**
   * The reads running that could not list a pipeline; at the ceiling the task stops for the human.
   * A read that never reached the host is no read of it, so it neither counts nor resets.
   */
  private int counted(String taskId, TaskState task, DeployPipelines.Reading reading) {
    if (reading.kind() == DeployPipelines.Kind.UNREACHED) {
      return unreadOf(task);
    }
    boolean unread = reading.kind() == DeployPipelines.Kind.UNREAD;
    if (!unread && unreadOf(task) == 0) {
      return 0;
    }
    int running = reports.deployReadOn(taskId, readAt(task), unread ? reading.project() : null);
    if (running >= ChecksUnread.CEILING && !task.work().stopped()) {
      doors
          .stops()
          .stop(
              taskId,
              TaskStop.Trigger.DEPLOY_UNREAD,
              running + " reads running could not list the deploy pipeline: " + reading.said());
    }
    return running;
  }

  private static int unreadOf(TaskState task) {
    return task.work().deploymentOrNone().targets().stream()
        .mapToInt(Deployment.Target::unreadReads)
        .max()
        .orElse(0);
  }

  /** A pipeline reading and the unread reads running after it. */
  record Counted(DeployPipelines.Reading reading, int unreadRunning) {}
}
