package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.time.Clock;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/** What a read of the pipelines on the deploy branch writes to a task live on it. */
@RequiredArgsConstructor
public final class DeployReports {

  private final ReducingStore tasks;
  private final Clock clock;

  /**
   * The line a task live on the deploy branch carries while jagt reads the pipeline on its deploy
   * commit; any other task is left alone.
   */
  public void deployLine(String taskId, Generation readAt, String message) {
    tasks.reduce(
        taskId,
        (reducer, task) ->
            reducer
                .turns()
                .observed(
                    task,
                    readAt,
                    current ->
                        !StageStatuses.checkedWhereItLanded(current.standing().status())
                                || message.equals(current.standing().message())
                            ? current
                            : Reduction.stayed(current, message, false, clock.millis())));
  }

  /**
   * A pipeline red on the code on {@code project}'s deploy commit, recorded as the conflict the
   * deploy is held by, with its line, for the tick to hand back. A task not live on the deploy
   * branch, or whose deploy already stands in conflict, is left alone.
   */
  public void deployRed(String taskId, Generation readAt, String project, String message) {
    tasks.reduce(
        taskId,
        (reducer, task) ->
            reducer
                .turns()
                .observed(task, readAt, current -> redOn(reducer, current, project, message)));
  }

  private TaskState redOn(TaskReducer reducer, TaskState current, String project, String message) {
    Deployment deployment = current.work().deployment();
    if (!StageStatuses.checkedWhereItLanded(current.standing().status())
        || deployment == null
        || deployment.conflictedTarget().isPresent()) {
      return current;
    }
    return Reduction.stayed(
        reducer
            .deploys()
            .deployStepped(
                current,
                new DeployStep.Conflicted(project, Deployment.Cause.RED_PIPELINE),
                clock.millis()),
        message,
        false,
        clock.millis());
  }

  /**
   * A later green pipeline on each held repository's deploy branch, containing its deploy commit,
   * recorded as ending the red pipelines the deploy is held by, with its line, for the tick to
   * land. A deploy held by anything else is left alone.
   */
  public void deployRedDisproved(String taskId, Generation readAt, String message) {
    tasks.reduce(
        taskId,
        (reducer, task) ->
            reducer
                .turns()
                .observed(task, readAt, current -> redDisprovedOn(reducer, current, message)));
  }

  private TaskState redDisprovedOn(TaskReducer reducer, TaskState current, String message) {
    Deployment deployment = current.work().deployment();
    if (deployment == null || !deployment.heldByRedPipeline()) {
      return current;
    }
    TaskState disproved =
        reducer.deploys().deployStepped(current, new DeployStep.RedDisproved(), clock.millis());
    TaskState released =
        reducer.standing().ended(disproved, TaskStop.Trigger.Ends.OWNED, "", clock.millis());
    boolean stopEnded = disproved.work().stopped() && !released.work().stopped();
    return Reduction.stayed(
        released,
        stopEnded ? message + "; the conflict ended, so its stop ended" : message,
        false,
        clock.millis());
  }

  /**
   * Marks {@code bare} as the landed targets that settled with no pipeline listed; a target listed
   * since is cleared.
   */
  public void deployBare(String taskId, Generation readAt, List<String> bare) {
    tasks.reduce(
        taskId,
        (reducer, task) ->
            reducer
                .turns()
                .observed(
                    task,
                    readAt,
                    current ->
                        reducer
                            .deploys()
                            .deployStepped(current, new DeployStep.Bare(bare), clock.millis())));
  }

  /**
   * Counts a read that could not list {@code unread}'s pipeline, null where it listed every one;
   * the reads running, at most.
   */
  public int deployReadOn(String taskId, Generation readAt, @Nullable String unread) {
    tasks.reduce(
        taskId,
        (reducer, task) ->
            reducer
                .turns()
                .observed(
                    task,
                    readAt,
                    current ->
                        reducer
                            .deploys()
                            .deployStepped(
                                current, new DeployStep.ReadOn(unread), clock.millis())));
    return tasks
        .task(taskId)
        .map(taskState -> taskState.work().deployment())
        .map(deployment ->
            deployment.targets().stream().mapToInt(Deployment.Target::unreadReads).max().orElse(0))
        .orElse(0);
  }

  /**
   * A pipeline red on the code in {@code project}, at {@code url}, recorded so the re-run it is
   * owed is sent once, by the reconcile job.
   */
  public void deployRedRead(String taskId, String project, String url) {
    tasks.reduce(
        taskId,
        (reducer, task) ->
            reducer
                .deploys()
                .deployStepped(task, new DeployStep.RedRead(project, url), clock.millis()));
  }

  public void deployGreen(String taskId, Generation readAt) {
    tasks.reduce(
        taskId,
        (reducer, task) ->
            reducer
                .turns()
                .observed(
                    task,
                    readAt,
                    current ->
                        reducer
                            .deploys()
                            .deployStepped(current, new DeployStep.Green(), clock.millis())));
  }

  public void deployAsked(String taskId, String digest) {
    tasks.reduce(
        taskId,
        (reducer, task) ->
            reducer.deploys().deployStepped(task, new DeployStep.Asked(digest), clock.millis()));
  }
}
