package dev.jagt.orchestrator.service.delivery;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.GitCommands;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.worktree.change.TargetBranch;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.Remote;
import dev.jagt.orchestrator.task.repo.RepoChange;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What jagt reads and writes in a task's worktree to publish its branch. */
@Component
@RequiredArgsConstructor
public class BranchPublication {

  private final GitCommands git;
  private final RepositoryReads reads;
  private final WorktreeChanges changes;
  private final ConfigService configService;

  /** The repository has a request, or holds work; one git cannot read refuses. */
  public boolean carries(TaskState task, TaskRepo repo) {
    if (repo.hasReviewRequest() && !repo.finished()) {
      return true;
    }
    String project = Objects.requireNonNull(repo.project());
    String target = TargetBranch.of(task, configService.project(project));
    return switch (changes.snapshot(project, Objects.requireNonNull(repo.worktreePath()), target)) {
      case RepoChange.Read read -> read.holdsWork();
      case RepoChange.Unreadable unreadable ->
          throw new IllegalArgumentException(
              "git cannot read " + project + " (" + unreadable.cause() + ")");
      case null -> throw new IllegalStateException("no snapshot of " + project);
    };
  }

  /** The subject of the branch's last commit. */
  public String subject(String worktreePath) {
    return git.run(Path.of(worktreePath), List.of("git", "log", "-1", "--format=%s"))
        .expectSuccess("git log in " + worktreePath)
        .stdout()
        .strip();
  }

  /**
   * Pushes {@code branch} to its own ref, with a lease where the plain push is refused because the
   * session rebased; the remote's address, which the host is asked about.
   */
  public String publish(String project, String worktreePath, String branch) {
    Path worktree = Path.of(worktreePath);
    Remote remote = git.remote(worktree);
    String ref = "refs/heads/" + branch + ":refs/heads/" + branch;
    var pushed = git.run(worktree, List.of("git", "push", remote.name(), ref));
    if (pushed.exitCode() != 0 && pushed.stderr().contains("rejected")) {
      pushed = git.run(worktree, List.of("git", "push", "--force-with-lease", remote.name(), ref));
    }
    if (pushed.exitCode() != 0) {
      throw new IllegalArgumentException(
          "git push of " + branch + " was refused: " + pushed.stderr().strip());
    }
    return reads.remoteUrl(Path.of(configService.project(project).path()));
  }
}
