package dev.jagt.orchestrator.service.worktree;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.git.Teardown;
import dev.jagt.orchestrator.service.git.WorktreeDisposal;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.io.UncheckedIOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** The checkouts of repositories a task no longer has, which nothing else would ever delete. */
@Component
@RequiredArgsConstructor
@Slf4j
public class RetiredWorktrees {

  private final WorktreeDisposal worktreeDisposal;

  private final RepositoryReads repositoryReads;
  private final AgentSessions sessions;
  private final OrchestratorPaths paths;

  /**
   * Whether a repository's project had left the configuration, its worktree then staying on disk.
   */
  public boolean remove(String taskId, List<TaskRepo> repos, Map<String, ProjectConfig> projects) {
    boolean anyProjectMissing = false;
    for (TaskRepo repo : repos) {
      if (repo.project() == null) {
        sessions.forgetWorktree(Path.of(repo.worktreePath()));
        removeScratch(taskId, Path.of(repo.worktreePath()));
        continue;
      }
      // The agent's record of the worktree goes too, or the next session there stops at the prompt
      // it answers.
      sessions.forgetWorktree(Path.of(repo.worktreePath()));
      ProjectConfig project = projects.get(repo.project());
      if (project == null) {
        anyProjectMissing = true;
        worktreeDisposal.discardDiffWorktrees(taskId, Objects.requireNonNull(repo.project()));
        log.atWarn()
            .setMessage("worktree removal skipped")
            .addKeyValue("task", taskId)
            .addKeyValue("project", repo.project())
            .addKeyValue("cause", "not in jagt.yml")
            .log();
        continue;
      }
      Path projectPath = Path.of(project.path());
      worktreeDisposal.removeWorktree(
          projectPath,
          Path.of(repo.worktreePath()),
          null,
          Teardown.of(repo.project(), taskId, project));
      // An abandoned deploy conflict leaves a jagt-deploy-* worktree and branch behind.
      worktreeDisposal.removeDeployWorktreeIfPresent(
          projectPath, paths.deployWorktree(repo.project(), taskId), taskId);
      Path recorded = Path.of(repo.worktreePath());
      worktreeDisposal.removeDeployWorktreeIfPresent(
          projectPath, recorded.resolveSibling(recorded.getFileName() + "-deploy"), taskId);
      // A diff opened from the board cuts throwaway checkouts in the temp directory; nothing else
      // ends them.
      worktreeDisposal.removeDiffWorktrees(
          projectPath, taskId, Objects.requireNonNull(repo.project()));
    }
    return anyProjectMissing;
  }

  private void removeScratch(String taskId, Path folder) {
    if (paths.isScratchOf(folder, taskId)) {
      FileIo.deleteTree(folder);
    }
  }

  /**
   * The trusted git entries of {@code leaving}'s checkout that no other repository of {@code task}
   * also holds; none where git cannot be read, so the trust stays as it was.
   */
  public Set<String> trustedOnlyBy(String taskId, TaskState task, TaskRepo leaving) {
    try {
      Set<String> own =
          new HashSet<>(repositoryReads.gitState(worktreesOf(List.of(leaving))).keySet());
      List<TaskRepo> staying =
          task.repos().stream()
              .filter(repo -> !Objects.equals(repo.project(), leaving.project()))
              .toList();
      own.removeAll(repositoryReads.gitState(worktreesOf(staying)).keySet());
      return own;
    } catch (IllegalStateException | UncheckedIOException | InvalidPathException unreadable) {
      log.atWarn()
          .setMessage("git state of leaving repository not read")
          .addKeyValue("task", taskId)
          .addKeyValue("project", leaving.project())
          .addKeyValue("cause", unreadable.toString())
          .addKeyValue("effect", "its trusted entries stay on the task")
          .log();
      return Set.of();
    }
  }

  private static List<Path> worktreesOf(List<TaskRepo> repos) {
    return repos.stream()
        .map(TaskRepo::worktreePath)
        .filter(path -> path != null && !path.isBlank())
        .map(Path::of)
        .toList();
  }
}
