package dev.jagt.orchestrator.service.worktree.change;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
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

  static void reportUnreadable(@Nullable String worktreePath, RuntimeException cause) {
    log.atWarn()
        .setMessage("worktree read failed")
        .addKeyValue("path", worktreePath)
        .addKeyValue("cause", cause.toString())
        .log();
  }
}
