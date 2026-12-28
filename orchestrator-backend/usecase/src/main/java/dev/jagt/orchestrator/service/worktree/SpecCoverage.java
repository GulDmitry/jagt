package dev.jagt.orchestrator.service.worktree;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.ChangedFiles;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Whether a task's diff in one repository touches a path the repository's specs cover. Where that
 * cannot be said, it does.
 */
@Component
@RequiredArgsConstructor
@Slf4j
class SpecCoverage {

  private final ConfigService configService;
  private final ChangedFiles changedFiles;

  boolean touched(TaskState task, TaskRepo repo) {
    ProjectConfig project = configService.load().projects().get(repo.project());
    if (project == null || project.specs() == null || repo.worktreePath() == null) {
      return true;
    }
    List<String> covers = project.specs().covers();
    return covers.isEmpty() || coveredPathChanged(task, repo, project, covers);
  }

  private boolean coveredPathChanged(
      TaskState task, TaskRepo repo, ProjectConfig project, List<String> covers) {
    try {
      List<String> changed =
          changedFiles.changedPaths(
              Path.of(project.path()).toAbsolutePath().normalize(),
              Path.of(repo.worktreePath()),
              task.ticket().baseBranchOr(project.baseBranch()));
      return LocalFiles.firstMatching(covers, changed).isPresent();
    } catch (Processes.CommandFailed | IllegalArgumentException e) {
      log.atWarn()
          .setMessage("specs diff unread")
          .addKeyValue("project", repo.project())
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "specs owed")
          .log();
      return true;
    }
  }
}
