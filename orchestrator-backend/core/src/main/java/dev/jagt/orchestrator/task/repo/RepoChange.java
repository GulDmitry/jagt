package dev.jagt.orchestrator.task.repo;

import dev.jagt.orchestrator.task.observe.Coverage;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.ProjectName;

/** One repository's change, read once: what its worktree holds, or that git could not say. */
public sealed interface RepoChange extends Observation {

  /**
   * Whether the repository holds work no ship has carried: all its work once its request is
   * finished, else what is new to ship. Ignorance counts as holding it.
   */
  boolean carries(boolean finished);

  /**
   * Git answered for every question asked of the repository. {@code untracked} is read only where
   * no tracked file changed: the derived answers never need it then.
   */
  record Read(
      ProjectName project,
      boolean trackedChanged,
      boolean untracked,
      boolean aheadOfTarget,
      boolean unpublished)
      implements RepoChange {

    private static final Coverage WHOLE = new Coverage(1, 1);

    @Override
    public Coverage coverage() {
      return WHOLE;
    }

    /** Any work at all: an untracked file included, or a commit the target lacks. */
    public boolean holdsWork() {
      return uncommitted() || aheadOfTarget;
    }

    /** What a request would carry: an untracked file alone is the session's own. */
    public boolean holdsChange() {
      return trackedChanged || aheadOfTarget;
    }

    /** Work no ship has carried: uncommitted, or a HEAD its remote branch lacks. */
    public boolean newToShip() {
      return uncommitted() || unpublished;
    }

    public boolean uncommitted() {
      return trackedChanged || untracked;
    }

    @Override
    public boolean carries(boolean finished) {
      return finished ? holdsWork() : newToShip();
    }
  }

  /** Git failed for this repository; no question about it has an answer. */
  record Unreadable(ProjectName project, Cause cause) implements RepoChange {

    @Override
    public Coverage coverage() {
      return Coverage.NONE;
    }

    @Override
    public boolean carries(boolean finished) {
      return true;
    }
  }
}
