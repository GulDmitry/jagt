package dev.jagt.orchestrator.service.git;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** What a worktree changed since a commit it once stood on. */
@Service
@RequiredArgsConstructor
public class CommitReads {

  private final GitCommands git;
  private final DiffReads diffReads;

  /** The commit the worktree stands on. */
  public String head(Path projectPath, Path worktree) {
    return git.locked(
        projectPath,
        () ->
            git.run(worktree, List.of("git", "rev-parse", "HEAD"))
                .expectSuccess("git rev-parse in " + worktree)
                .stdout()
                .strip());
  }

  /**
   * What the worktree changed since {@code commit}, read like {@link DiffReads#changesSince}; EMPTY
   * where {@code commit} is no ancestor of HEAD any more.
   */
  public Optional<Changes> changesSince(
      Path projectPath, Path worktree, String commit, int maxChars) {
    return git.locked(
        projectPath,
        () ->
            ancestor(worktree, commit)
                ? Optional.of(diffReads.changesFrom(worktree, commit, maxChars))
                : Optional.empty());
  }

  private boolean ancestor(Path worktree, String commit) {
    return git.run(worktree, List.of("git", "merge-base", "--is-ancestor", commit, "HEAD"))
            .exitCode()
        == 0;
  }
}
