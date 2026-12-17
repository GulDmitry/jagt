package dev.jagt.orchestrator.service.deploy;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/** What a deploy, its undo and the conflict registry read off a task's record, as pure facts. */
public final class DeployFacts {

  private DeployFacts() {}

  /** The deploy branches the task's repositories land on, each once, joined by a comma. */
  public static String deployBranches(TaskState task, Map<String, ProjectConfig> projects) {
    return task.repos().stream()
        .map(repo -> projects.get(repo.project()))
        .filter(project -> project != null && project.deployBranch() != null)
        .map(ProjectConfig::deployBranch)
        .distinct()
        .collect(Collectors.joining(", "));
  }

  /**
   * What the task's deployment waits on, as its record says; none while it stands in no conflict.
   */
  public static Optional<Deployment.Cause> conflictCause(TaskState task) {
    return Optional.ofNullable(task.work().deployment())
        .flatMap(Deployment::conflictedTarget)
        .map(target -> Objects.requireNonNull(target.progress().conflict()).cause());
  }

  /** Whether the deploy waits for its pipeline, as its record says. */
  public static boolean handedBackForItsPipeline(TaskState task) {
    return conflictCause(task).filter(cause -> cause == Deployment.Cause.RED_PIPELINE).isPresent();
  }

  /** The deploy branch must NEVER be the base branch tasks are cut from. */
  public static void requireDeployable(DeployTargets.Target target) {
    ProjectConfig project = target.config();
    if (project.deployBranch() == null || project.deployBranch().isBlank()) {
      throw Refusal.byState(
          "Project '"
              + target.project()
              + "' has no deployBranch in jagt.yml — set it to enable deploy");
    }
    if (project.deploysIntoTheBaseBranch()) {
      throw Refusal.byState(
          "REFUSED: deployBranch equals the base branch '"
              + project.baseBranchName()
              + "'. jagt must never merge into the branch tasks are created from — point"
              + " deployBranch at a downstream branch (e.g. dev).");
    }
  }

  public static String names(List<String> names) {
    return names.isEmpty() ? "none" : String.join(", ", names);
  }

  /** A cause without a message must not end the report in the word "null". */
  public static String because(RuntimeException cause) {
    String message = cause.getMessage();
    return message == null || message.isBlank() ? "" : " " + message;
  }
}
