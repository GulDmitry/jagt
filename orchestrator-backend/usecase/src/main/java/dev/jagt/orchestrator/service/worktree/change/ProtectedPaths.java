package dev.jagt.orchestrator.service.worktree.change;

import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.worktree.LocalFiles;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** The paths a project keeps from its sessions: a write to one is refused. */
@Component
@RequiredArgsConstructor
@Slf4j
public class ProtectedPaths {

  private final ConfigService configService;

  /** Why a write to {@code file} is refused, or empty where no repository of the task keeps it. */
  public Optional<String> refusal(TaskState task, @Nullable String file) {
    return file == null ? Optional.empty() : refusalOf(task, file);
  }

  private Optional<String> refusalOf(TaskState task, String file) {
    return task.repos().stream()
        .flatMap(repo -> protectedIn(repo, file).stream())
        .findFirst()
        .map(hit ->
            "jagt refuses this write: "
                + hit.path()
                + " is protected by orchestrator.projects."
                + hit.project()
                + ".protectedPaths. Report outcome=question naming the change you need, never"
                + " edit it.");
  }

  private Optional<Hit> protectedIn(TaskRepo repo, String file) {
    if (repo.project() == null || repo.worktreePath() == null) {
      return Optional.empty();
    }
    return hitIn(repo.project(), repo.worktreePath(), file);
  }

  private Optional<Hit> hitIn(String project, String worktree, String file) {
    Path root = Path.of(worktree).normalize();
    Path target = root.resolve(file).normalize();
    if (!target.startsWith(root)) {
      return Optional.empty();
    }
    return globsOf(project)
        .flatMap(
            globs -> LocalFiles.firstMatching(globs, List.of(root.relativize(target).toString())))
        .map(path -> new Hit(project, path));
  }

  private Optional<List<String>> globsOf(String project) {
    try {
      return Optional.of(configService.project(project).protectedPaths());
    } catch (IllegalArgumentException unknown) {
      log.atWarn()
          .setMessage("protected paths unread")
          .addKeyValue("project", project)
          .addKeyValue("cause", Causes.of(unknown))
          .addKeyValue("effect", "no path is protected")
          .log();
      return Optional.empty();
    }
  }

  private record Hit(String project, String path) {}
}
