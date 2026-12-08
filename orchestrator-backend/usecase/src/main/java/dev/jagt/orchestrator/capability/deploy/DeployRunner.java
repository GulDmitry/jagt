package dev.jagt.orchestrator.capability.deploy;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.deploy.DeployTargets;
import dev.jagt.orchestrator.service.deploy.DeployTargets.Target;
import dev.jagt.orchestrator.service.git.ForeignDeployWorktreeException;
import dev.jagt.orchestrator.service.git.GitDeploy;
import dev.jagt.orchestrator.service.git.MergeConflictException;
import dev.jagt.orchestrator.service.git.NothingToDeployException;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Advances a deploy from where its record stands: one git step per repository, each fed to the
 * reducer as the {@link DeployStep} it was, until the press ends, a conflict is handed back or a
 * repository cannot start.
 */
@Component
@RequiredArgsConstructor
public class DeployRunner {

  private final StateService stateService;
  private final DeployTargets deployTargets;
  private final GitDeploy gitDeploy;
  private final Clock clock;

  public void open(String taskId, List<Target> targets) {
    DeployStep opened =
        new DeployStep.Opened(
            targets.stream()
                .map(target -> Deployment.Target.of(target.project(), target.deployBranch()))
                .toList());
    stateService.reduce(
        taskId, (reducer, t) -> reducer.deploys().deployStepped(t, opened, clock.millis()));
  }

  public Outcome advance(String taskId) {
    TaskState task = requireTask(taskId);
    List<Target> targets = deployTargets.deployable(task);
    int from = Objects.requireNonNull(task.work().deployment()).at();
    DeployProgress landing = new DeployProgress();
    for (int i = from; i < targets.size(); i++) {
      Outcome stopped = land(taskId, targets, i, landing);
      if (stopped != null) {
        return stopped;
      }
    }
    List<String> blocked = blocked(requireTask(taskId), from);
    if (!blocked.isEmpty()) {
      return DeployOutcomes.notFinished(
          taskId, landing.merged(), blocked, Objects.requireNonNull(landing.obstacle()));
    }
    // Nothing landed and nothing resumed past means there was nothing to deploy at all.
    NothingToDeployException idle = landing.idle();
    if (landing.merged().isEmpty() && idle != null && from == 0) {
      throw idle;
    }
    return DeployOutcomes.deployed(
        taskId, requireTask(taskId), targets, from, landing.merged(), landing.nothingToDo());
  }

  private TaskState requireTask(String taskId) {
    return stateService.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskId));
  }

  private static List<String> blocked(TaskState task, int from) {
    List<Deployment.Target> recorded = Objects.requireNonNull(task.work().deployment()).targets();
    return recorded.subList(Math.min(from, recorded.size()), recorded.size()).stream()
        .filter(Deployment.Target::isBlocked)
        .map(Deployment.Target::project)
        .toList();
  }

  // whatever a repository's deploy throws, the task records where it stopped part way
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private @Nullable Outcome land(
      String taskId, List<Target> targets, int at, DeployProgress landing) {
    Target target = targets.get(at);
    try {
      String commit = gitDeploy.mergeIntoAndPush(target.path(), taskId, target.deployBranch());
      landing.land(target.project(), commit);
      boolean fix = gitDeploy.isFix(target.path(), commit);
      long now = clock.millis();
      DeployStep landed =
          fix
              ? new DeployStep.Fixed(target.project(), commit)
              : new DeployStep.Merged(target.project(), commit);
      DeployStep pushed = new DeployStep.Pushed(target.project(), now);
      stateService.reduce(
          taskId,
          (reducer, t) ->
              reducer
                  .deploys()
                  .deployStepped(reducer.deploys().deployStepped(t, landed, now), pushed, now));
    } catch (NothingToDeployException e) {
      landing.idleAt(target.project(), e);
    } catch (ForeignDeployWorktreeException e) {
      // The sibling holding the shared path is in this very list, so coming back beats refusing.
      stateService.reduce(
          taskId,
          (reducer, t) ->
              reducer
                  .deploys()
                  .deployStepped(t, new DeployStep.Blocked(target.project()), clock.millis()));
      landing.obstructedBy(e);
    } catch (MergeConflictException e) {
      return handBackConflict(taskId, targets, at, e);
    } catch (RuntimeException e) {
      return DeployOutcomes.partWay(taskId, targets, at, e);
    }
    return null;
  }

  /**
   * Resolve on the DEPLOY side, never in the task branch: the request targets the base branch, so
   * merging the deploy branch into the task branch would balloon its diff with everything the
   * deploy branch carries.
   */
  private Outcome handBackConflict(
      String taskId, List<Target> targets, int at, MergeConflictException e) {
    Target conflicted = targets.get(at);
    stateService.reduce(
        taskId,
        (reducer, t) ->
            reducer
                .deploys()
                .deployStepped(
                    t,
                    new DeployStep.Conflicted(conflicted.project(), Deployment.Cause.MERGE),
                    clock.millis()));
    String half = targets.size() > 1 ? DeployOutcomes.halfState(targets, at) : "";
    String note = half.isEmpty() ? "" : " — " + half;
    String what =
        targets.size() > 1
            ? "CONFLICT merging "
                + conflicted.project()
                + " into "
                + conflicted.deployBranch()
                + ". "
                + half
            : "CONFLICT into " + conflicted.deployBranch() + ", nothing pushed.";
    return Outcome.conflict(
        "deploy "
            + taskId
            + ": "
            + what
            + " Resolve in "
            + e.deployWorktree()
            + " (`git add`), then `deploy "
            + taskId
            + "` again.",
        "resolve conflict in " + e.deployWorktree() + note);
  }
}
