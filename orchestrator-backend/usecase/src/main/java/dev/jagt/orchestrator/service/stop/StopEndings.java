package dev.jagt.orchestrator.service.stop;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.time.Clock;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** The stop a read of the checks, a refusal or a report ends, where its trigger names that end. */
@Service
@RequiredArgsConstructor
public class StopEndings {

  /**
   * The refusals of a read that show the checks a stop waited on are gone; any other refusal says
   * nothing about them.
   */
  private static final Set<ReviewSweepService.SweepResult.Kind> DISPROVING_KINDS =
      EnumSet.of(
          ReviewSweepService.SweepResult.Kind.GONE, ReviewSweepService.SweepResult.Kind.NO_MR);

  private final StateService stateService;
  private final Clock clock;

  /**
   * The stop a read of the checks ended: one whose trigger ends on a read, and the read listed the
   * checks, not red.
   */
  public Optional<TaskStop> endOnRead(String taskId, Pipeline read) {
    return endWhen(
        taskId,
        TaskStop.Trigger.Ends.HOST_READ,
        read != Pipeline.UNKNOWN && read != Pipeline.RED,
        "");
  }

  /** The stop a read listing every deploy pipeline ended: one whose trigger ends on it. */
  public Optional<TaskStop> endOnDeployRead(String taskId) {
    return endWhen(taskId, TaskStop.Trigger.Ends.DEPLOY_READ, true, "");
  }

  /** The stop a read of every input an acceptance round is given ended. */
  public Optional<TaskStop> endOnInputRead(String taskId) {
    return endWhen(taskId, TaskStop.Trigger.Ends.INPUT_READ, true, "");
  }

  /** The stop that ended because the session's window runs again: one whose trigger ends on it. */
  public Optional<TaskStop> endOnSessionAlive(String taskId) {
    return endWhen(taskId, TaskStop.Trigger.Ends.SESSION_ALIVE, true, "");
  }

  /** The stop a session's report that is no wait ended: one whose trigger ends on it. */
  public Optional<TaskStop> endOnReport(String taskId) {
    return endWhen(taskId, TaskStop.Trigger.Ends.SESSION_REPORT, true, "");
  }

  /**
   * The stop a refused read ended: one whose trigger ends on a read, and the refusal says the
   * checks are no more on a request the stop was counted on; {@code request} is blank where the
   * refusal is about none.
   */
  public Optional<TaskStop> endOnRefusal(
      String taskId, ReviewSweepService.SweepResult.Kind refusal, String request) {
    return endWhen(
        taskId, TaskStop.Trigger.Ends.HOST_READ, DISPROVING_KINDS.contains(refusal), request);
  }

  private Optional<TaskStop> endWhen(
      String taskId, TaskStop.Trigger.Ends ends, boolean disproves, String request) {
    AtomicReference<@Nullable TaskStop> ended = new AtomicReference<>();
    stateService.reduce(
        taskId,
        (reducer, task) -> {
          TaskState after =
              disproves ? reducer.standing().ended(task, ends, request, clock.millis()) : task;
          if (task.work().stopped() && !after.work().stopped()) {
            ended.set(task.work().stop());
          }
          return after;
        });
    return Optional.ofNullable(ended.get());
  }
}
