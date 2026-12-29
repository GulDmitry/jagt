package dev.jagt.orchestrator.service.worktree.change;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Where a task's repositories are and whether git can read them. A worktree turning unreadable is
 * logged once, and once more when it reads again.
 */
@Slf4j
@Component
public class WorktreeRepos {

  private final ConfigService configService;
  private final Set<String> unreadable = ConcurrentHashMap.newKeySet();

  public WorktreeRepos(ConfigService configService) {
    this.configService = configService;
  }

  /** A task still planning in its scratch folder has no repository to measure. */
  static List<TaskRepo> placed(TaskState task) {
    return task.repos().stream().filter(repo -> repo.project() != null).toList();
  }

  ProjectConfig project(String project) {
    return configService.project(project);
  }

  Path projectPath(String project) {
    return Path.of(project(project).path()).toAbsolutePath().normalize();
  }

  <T> T readOrFailure(
      TaskState task, TaskRepo repo, Function<RepoPlace, T> read, Function<String, T> failed) {
    String project = Objects.requireNonNull(repo.project());
    try {
      String base = task.ticket().baseBranchOr(project(project).baseBranch());
      T result =
          read.apply(
              new RepoPlace(project, projectPath(project), Path.of(repo.worktreePath()), base));
      reportReadable(repo.worktreePath());
      return result;
    } catch (Processes.CommandFailed | IllegalArgumentException e) {
      reportUnreadable(repo.worktreePath(), e);
      return failed.apply(String.valueOf(e.getMessage()));
    }
  }

  void reportUnreadable(@Nullable String worktreePath, RuntimeException cause) {
    if (unreadable.add(String.valueOf(worktreePath))) {
      log.atWarn()
          .setMessage("worktree read failed")
          .addKeyValue("path", worktreePath)
          .addKeyValue("cause", cause.toString())
          .log();
    }
  }

  void reportReadable(@Nullable String worktreePath) {
    if (unreadable.remove(String.valueOf(worktreePath))) {
      log.atInfo().setMessage("worktree read again").addKeyValue("path", worktreePath).log();
    }
  }

  record RepoPlace(String project, Path projectPath, Path worktree, String base) {}
}
