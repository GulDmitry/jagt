package dev.jagt.orchestrator.service.worktree.change;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

@Slf4j
final class WorktreeRepos {

  private WorktreeRepos() {}

  /** A task still planning in its scratch folder has no repository to measure. */
  static List<TaskRepo> placed(TaskState task) {
    return task.repos().stream().filter(repo -> repo.project() != null).toList();
  }

  static Path projectPath(ConfigService configService, String project) {
    return Path.of(configService.project(project).path()).toAbsolutePath().normalize();
  }

  static <T> T readOrFailure(
      ConfigService configService,
      TaskState task,
      TaskRepo repo,
      Function<RepoPlace, T> read,
      Function<String, T> failed) {
    String project = Objects.requireNonNull(repo.project());
    try {
      String base = task.ticket().baseBranchOr(configService.project(project).baseBranch());
      return read.apply(
          new RepoPlace(
              project, projectPath(configService, project), Path.of(repo.worktreePath()), base));
    } catch (Processes.CommandFailed | IllegalArgumentException e) {
      reportUnreadable(repo.worktreePath(), e);
      return failed.apply(String.valueOf(e.getMessage()));
    }
  }

  static void reportUnreadable(@Nullable String worktreePath, RuntimeException cause) {
    log.atWarn()
        .setMessage("worktree read failed")
        .addKeyValue("path", worktreePath)
        .addKeyValue("cause", cause.toString())
        .log();
  }

  record RepoPlace(String project, Path projectPath, Path worktree, String base) {}
}
