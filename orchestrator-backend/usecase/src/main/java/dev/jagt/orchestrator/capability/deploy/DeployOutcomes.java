package dev.jagt.orchestrator.capability.deploy;

import static dev.jagt.orchestrator.service.deploy.DeployFacts.because;
import static dev.jagt.orchestrator.service.deploy.DeployFacts.names;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.service.deploy.DeployTargets.Target;
import dev.jagt.orchestrator.service.git.ForeignDeployWorktreeException;
import dev.jagt.orchestrator.service.git.GitShas;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** The outcomes of a deploy advance, worded from what landed and what did not. */
final class DeployOutcomes {

  private static final int ONE_TARGET = 1;

  private DeployOutcomes() {}

  /**
   * At least one repository never started, so the task is NOT deployed. A repeat is advised only
   * where something DID land: the holder of the shared path is then a sibling that has just
   * released it. With nothing landed nothing was released either, so the obstacle itself is what
   * the human is told.
   */
  static Outcome notFinished(
      String taskId,
      Map<String, String> merged,
      List<String> blocked,
      ForeignDeployWorktreeException obstacle) {
    List<String> landed = List.copyOf(merged.keySet());
    String next =
        landed.isEmpty()
            ? " never started: " + obstacle.getMessage()
            : " could not start while the shared deploy worktree path held another repository's"
                + " checkout. Run `deploy "
                + taskId
                + "` again.";
    return Outcome.partial(
        "deploy " + taskId + ": merged " + names(landed) + ", but " + names(blocked) + next,
        "deploy stopped part way — live on the deploy branch: "
            + names(landed)
            + ". NOT deployed: "
            + names(blocked)
            + ".",
        null);
  }

  /**
   * Both sides of a part-way deploy, named. Read from WHERE the sequence stopped rather than from
   * the recorded merge commits: those outlive the round that made them, so after a second ship
   * every repository reads as live.
   */
  static String halfState(List<Target> targets, int stoppedAt) {
    List<String> live = targets.subList(0, stoppedAt).stream().map(Target::project).toList();
    List<String> pending =
        targets.subList(stoppedAt, targets.size()).stream().map(Target::project).toList();
    return "Live on the deploy branch: " + names(live) + ". NOT deployed: " + names(pending) + ".";
  }

  static Outcome deployed(
      String taskId,
      TaskState task,
      List<Target> targets,
      int from,
      Map<String, String> merged,
      List<String> nothingToDo) {
    String stamp = "deployed to " + names(deployBranches(targets));
    if (targets.size() == ONE_TARGET) {
      Target only = targets.getFirst();
      return Outcome.ok(
          "Merged "
              + taskId
              + " into "
              + only.deployBranch()
              + " ("
              + GitShas.shortSha(merged.get(only.project()))
              + "); DEPLOYED",
          stamp);
    }
    List<String> landed =
        targets.stream()
            .filter(target -> merged.containsKey(target.project()))
            .map(target ->
                target.project()
                    + " into "
                    + target.deployBranch()
                    + " ("
                    + GitShas.shortSha(merged.get(target.project()))
                    + ")")
            .toList();
    // A resumed sequence merged only its tail; the whole picture is what the human is owed.
    List<Deployment.Target> recorded = Objects.requireNonNull(task.work().deployment()).targets();
    List<String> earlier =
        targets.subList(0, from).stream()
            .map(target -> {
              String merge =
                  recorded
                      .get(task.work().deployment().indexOf(target.project()))
                      .landing()
                      .merge();
              return merge == null
                  ? target.project()
                  : target.project() + " (" + GitShas.shortSha(merge) + ")";
            })
            .toList();
    String already = earlier.isEmpty() ? "" : ", already on the deploy branch: " + names(earlier);
    String idle = nothingToDo.isEmpty() ? "" : ", nothing to deploy in " + names(nothingToDo);
    return Outcome.ok(
        "deploy " + taskId + ": merged " + names(landed) + already + idle + "; DEPLOYED", stamp);
  }

  /**
   * A deploy that broke off for a reason no resolution is waiting on. The status is left alone,
   * there being nothing to resolve in a worktree; the message is stamped anyway, a console line
   * being no record.
   */
  static Outcome partWay(String taskId, List<Target> targets, int at, RuntimeException cause) {
    if (targets.size() == ONE_TARGET || at == 0) {
      throw cause;
    }
    String half = halfState(targets, at);
    return Outcome.partial(
        "deploy " + taskId + " stopped part way. " + half + because(cause),
        "deploy stopped part way — " + half,
        cause);
  }

  private static List<String> deployBranches(List<Target> targets) {
    Set<String> branches = new LinkedHashSet<>(targets.stream().map(Target::deployBranch).toList());
    return List.copyOf(branches);
  }
}
