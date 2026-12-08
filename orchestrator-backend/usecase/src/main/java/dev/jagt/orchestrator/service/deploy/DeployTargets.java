package dev.jagt.orchestrator.service.deploy;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Each repository of a task paired with where it lands, as the deploy, its undo and the conflict
 * registry read it.
 */
@Component
@RequiredArgsConstructor
public class DeployTargets {

  private final ConfigService configService;

  /**
   * Every repository the task works in. All resolved before anything is pushed, so a project
   * misconfigured at the end of the list cannot be discovered half way through.
   */
  public List<Target> all(TaskState task) {
    List<Target> targets = new ArrayList<>();
    for (TaskRepo repo : task.repos()) {
      ProjectConfig config = configService.project(Objects.requireNonNull(repo.project()));
      targets.add(
          new Target(
              repo.project(), config, Objects.requireNonNullElse(config.deployBranch(), "")));
    }
    return targets;
  }

  /** The repositories a deploy lands in: those naming a deploy branch. */
  public List<Target> deployable(TaskState task) {
    return all(task).stream().filter(DeployTargets::hasDeployBranch).toList();
  }

  /** Those a deploy passes over because no deploy branch is configured. */
  public List<Target> skipped(TaskState task) {
    return all(task).stream().filter(target -> !hasDeployBranch(target)).toList();
  }

  private static boolean hasDeployBranch(Target target) {
    return !target.deployBranch().isBlank();
  }

  /**
   * The repositories an undo has something to take out, and ONLY those: a repository that never
   * landed must not stand between a human and the merge that is live, whatever became of its
   * configuration since.
   */
  public List<Target> landed(TaskState task) {
    List<Target> landed = new ArrayList<>();
    for (Deployment.Target recorded :
        Optional.ofNullable(task.work().deployment()).map(Deployment::targets).orElse(List.of())) {
      if (recorded.landed()) {
        landed.add(recorded(recorded, configService.project(recorded.project())));
      }
    }
    return landed;
  }

  /** The project as configured now, none where it left jagt.yml or names no deploy branch. */
  public Optional<Target> configured(String project) {
    return Optional.ofNullable(configService.load().projects().get(project))
        .filter(config -> config.deployBranch() != null && !config.deployBranch().isBlank())
        .map(config -> new Target(project, config, Objects.requireNonNull(config.deployBranch())));
  }

  /**
   * Read where the project is still configured: a recipe for the human must survive one that was
   * removed.
   */
  public Optional<String> deployBranch(String project) {
    return Optional.ofNullable(configService.load().projects().get(project))
        .map(ProjectConfig::deployBranch)
        .filter(branch -> !branch.isBlank());
  }

  /**
   * Where a deploy handed back from a conflict waits: the target its record flags conflicted. A
   * project gone from the configuration holds nothing to wait in.
   */
  public Optional<Target> stopped(TaskState task) {
    if (!StageStatuses.deployConflicted(task.standing().status())) {
      return Optional.empty();
    }
    Map<String, ProjectConfig> projects = configService.load().projects();
    return Optional.ofNullable(task.work().deployment())
        .flatMap(Deployment::conflictedTarget)
        .filter(recorded -> projects.containsKey(recorded.project()))
        .map(recorded ->
            recorded(recorded, Objects.requireNonNull(projects.get(recorded.project()))));
  }

  /** The branch the press recorded, the configured one where the record holds none. */
  private static Target recorded(Deployment.Target recorded, ProjectConfig config) {
    return new Target(
        recorded.project(),
        config,
        recorded.deployBranch().isBlank()
            ? Objects.requireNonNullElse(config.deployBranch(), "")
            : recorded.deployBranch());
  }

  public record Target(String project, ProjectConfig config, String deployBranch) {

    public Path path() {
      return Path.of(config.path());
    }
  }
}
