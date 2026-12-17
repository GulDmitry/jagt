package dev.jagt.orchestrator.capability.deploy;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.deploy.DeployFacts;
import dev.jagt.orchestrator.service.deploy.DeployTargets;
import dev.jagt.orchestrator.service.deploy.DeployTargets.Target;
import dev.jagt.orchestrator.service.git.DeployState;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * One of the only two operations that write a SHARED branch; it does not check that the caller is
 * the human, that gate sits outside. A task spanning repositories lands one at a time and stops at
 * the first conflict: a shared branch cannot be written atomically, so the half-state is reported.
 */
@Service
@RequiredArgsConstructor
public class DeployService {

  private final StateService stateService;
  private final DeployTargets deployTargets;
  private final DeployState deployState;
  private final DeployRunner runner;

  private TaskState requireTask(String taskId) {
    return stateService.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskId));
  }

  public Outcome deploy(String rawTaskId) {
    String taskId = stateService.canonicalTaskId(rawTaskId);
    TaskState task = requireTask(taskId);
    List<Target> targets = deployTargets.deployable(task);
    List<Target> skipped = deployTargets.skipped(task);
    if (targets.isEmpty() && !skipped.isEmpty()) {
      throw Refusal.byState(
          "No repository has a deployBranch in jagt.yml: "
              + String.join(", ", skipped.stream().map(Target::project).toList())
              + " — set it to enable deploy");
    }
    targets.forEach(DeployFacts::requireDeployable);
    Optional<Target> waiting = waitingAt(task, taskId);
    requireTheFixStaged(task, taskId, waiting);
    if (resumeFrom(task, targets, waiting) == 0) {
      runner.open(taskId, targets);
    }
    return withSkipped(runner.advance(taskId), skipped);
  }

  private static Outcome withSkipped(Outcome outcome, List<Target> skipped) {
    if (skipped.isEmpty()) {
      return outcome;
    }
    String message = outcome.message();
    String note =
        (message.endsWith(".") ? " " : ". ")
            + "Skipped, no deployBranch in jagt.yml: "
            + String.join(", ", skipped.stream().map(Target::project).toList())
            + ".";
    return new Outcome(
        outcome.kind(), message + note, outcome.stamp(), outcome.stampMeans(), outcome.cause());
  }

  /**
   * A deploy handed back for its pipeline finishes with the session's fix, not with a merge of the
   * task again.
   */
  private void requireTheFixStaged(TaskState task, String taskId, Optional<Target> waiting) {
    waiting
        .filter(target ->
            DeployFacts.handedBackForItsPipeline(task)
                && !deployState.deployResolved(target.path(), taskId, target.deployBranch()))
        .ifPresent(target -> {
          throw Refusal.byState(
              "deploy "
                  + taskId
                  + " waits on the session's fix in "
                  + deployState.deployWorktreePath(target.path(), taskId)
                  + ": it is not staged in full yet."
                  + " Stage it, then deploy again.");
        });
  }

  /**
   * A recorded conflict whose worktree is gone cannot be resumed, and merging from the first
   * repository again would land twice.
   */
  private Optional<Target> waitingAt(TaskState task, String taskId) {
    Optional<Target> waiting = deployTargets.stopped(task);
    waiting
        .filter(target -> !deployState.hasDeployWorktree(target.path(), taskId))
        .ifPresent(target -> refuseGoneWorktree(target, taskId));
    return waiting;
  }

  private void refuseGoneWorktree(Target target, String taskId) {
    throw Refusal.byState(
        "deploy "
            + taskId
            + " waits on a conflict in "
            + target.project()
            + " but its deploy worktree "
            + deployState.deployWorktreePath(target.path(), taskId)
            + " is gone. `revert "
            + taskId
            + "` clears it.");
  }

  /**
   * Where a repeated deploy picks the sequence up. Only a task HANDED BACK from a conflict has one;
   * a worktree left over from any other round is not a resume point, and jumping to it would skip
   * the ones before it. So is a handed-back task whose conflicted repository left: its record holds
   * the first repository not yet pushed.
   */
  private int resumeFrom(TaskState task, List<Target> targets, Optional<Target> waiting) {
    return targets.size() == 1
        ? 0
        : waiting.map(targets::indexOf).orElseGet(() -> unpushedFrom(task));
  }

  private static int unpushedFrom(TaskState task) {
    Deployment deployment = task.work().deployment();
    return StageStatuses.deployConflicted(task.standing().status())
            && deployment != null
            && deployment.conflictedTarget().isEmpty()
            && deployment.at() < deployment.targets().size()
        ? deployment.at()
        : 0;
  }
}
