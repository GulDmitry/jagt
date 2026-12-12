package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.OneLine;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Frees a branch for a new checkout and puts the repository back where it was. */
@Component
@RequiredArgsConstructor
@Slf4j
public class CheckoutFreeing {

  private final GitCommands git;
  private final BranchQueries queries;

  /**
   * Frees {@code branch} by detaching the project's OWN repository where it stands, and answers how
   * to put it back if what follows fails. Another task's worktree refuses instead, a switch
   * carrying TRACKED changes with it. Detached IN PLACE, never moved to another ref, so the files
   * stay as the human left them.
   */
  Runnable freeCheckout(Path projectPath, String branch) {
    Optional<Path> checkout = queries.checkoutOf(projectPath, branch);
    // A registration whose directory was deleted by hand holds nothing. Pruning is scoped to that
    // discovery: an unconditional prune would unregister a worktree whose mount is merely away.
    if (checkout.filter(Files::isDirectory).isEmpty()) {
      if (checkout.isPresent()) {
        git.run(projectPath, List.of("git", "worktree", "prune"));
      }
      return () -> {};
    }
    Path held = checkout.get();
    if (!Directories.sameDirectory(held, projectPath)) {
      throw new PortFailure(
          "Branch '"
              + branch
              + "' is checked out at "
              + held
              + " — free it there (`git -C "
              + held
              + " switch --detach`), then run this again.");
    }
    if (!git.run(held, List.of("git", "status", "--porcelain", "--untracked-files=no"))
        .expectSuccess("git status in " + held)
        .stdout()
        .isBlank()) {
      throw new PortFailure(
          "Branch '"
              + branch
              + "' is checked out at "
              + held
              + " with uncommitted changes — commit or stash them, then run this again.");
    }
    var switched = git.run(held, List.of("git", "switch", "--detach"));
    if (switched.exitCode() != 0) {
      throw new PortFailure(
          "Branch '"
              + branch
              + "' is checked out at "
              + held
              + " and freeing it failed: "
              + switched.stderr().strip());
    }
    log.atWarn()
        .setMessage("repository detached")
        .addKeyValue("repo", held)
        .addKeyValue("branch", branch)
        .addKeyValue("effect", "branch moved to the task worktree")
        .log();
    return () -> reattach(held, branch);
  }

  /**
   * Puts a repository jagt detached back on {@code branch}, and answers what stopped it (null when
   * it worked or there was nothing to undo). Only a repository standing DETACHED AT THAT BRANCH'S
   * TIP is touched; anything else is not jagt's to move.
   */
  public String reattach(Path repository, String branch) {
    return git.locked(repository, () -> reattachDetached(repository, branch));
  }

  private @Nullable String reattachDetached(Path repository, String branch) {
    if (!detachedAt(repository, branch)) {
      return null;
    }
    var switched = git.run(repository, List.of("git", "switch", branch));
    if (switched.exitCode() == 0) {
      return null;
    }
    String why =
        switched.stderr().isBlank() ? switched.stdout().strip() : switched.stderr().strip();
    log.atWarn()
        .setMessage("branch restore failed")
        .addKeyValue("repo", repository)
        .addKeyValue("branch", branch)
        .addKeyValue("cause", OneLine.clipped(why))
        .log();
    return why;
  }

  private boolean detachedAt(Path repository, String branch) {
    if (git.run(repository, List.of("git", "symbolic-ref", "-q", "HEAD")).exitCode() == 0) {
      // on a branch: nothing jagt detached
      return false;
    }
    String head = git.run(repository, List.of("git", "rev-parse", "HEAD")).stdout().strip();
    String tip = git.run(repository, List.of("git", "rev-parse", branch)).stdout().strip();
    return !head.isBlank() && head.equals(tip);
  }

  static void run(Runnable restoreOnFailure, Runnable step) {
    try (Restore restore = new Restore(restoreOnFailure)) {
      step.run();
      restore.disarm();
    }
  }

  /** Closing restores unless disarmed; a failed restore rides along as the step's suppressed. */
  private static final class Restore implements AutoCloseable {

    private final Runnable restoreOnFailure;
    private boolean armed = true;

    Restore(Runnable restoreOnFailure) {
      this.restoreOnFailure = restoreOnFailure;
    }

    void disarm() {
      armed = false;
    }

    @Override
    public void close() {
      if (armed) {
        restoreOnFailure.run();
      }
    }
  }
}
