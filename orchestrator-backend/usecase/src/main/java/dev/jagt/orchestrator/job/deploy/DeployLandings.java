package dev.jagt.orchestrator.job.deploy;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.deploy.DeployFacts;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/** Where a deployed task's change landed, as the text the session is told. */
@RequiredArgsConstructor
class DeployLandings {

  private final ConfigService configService;

  String deployBranches(TaskState task) {
    return DeployFacts.deployBranches(task, configService.load().projects());
  }

  Optional<String> landed(String taskId, TaskState task) {
    Map<String, ProjectConfig> projects = configService.load().projects();
    String landed =
        task.work().deploymentOrNone().landedTargets().stream()
            .map(target -> landed(target, projects.get(target.project())))
            .collect(Collectors.joining("\n"));
    return landed.isEmpty() ? Optional.empty() : Optional.of(taskId + " is deployed:\n" + landed);
  }

  private static String landed(Deployment.Target target, @Nullable ProjectConfig project) {
    String commit = Objects.requireNonNull(target.tip());
    String sha = commit.length() > 8 ? commit.substring(0, 8) : commit;
    String branch =
        project == null || project.deployBranch() == null
            ? "its deploy branch"
            : project.deployBranch();
    return "- " + target.project() + ": " + sha + " on " + branch;
  }
}
