package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.repo.RequestPhase;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** The moves of a task's git trust and repositories. */
public final class RepoMoves {

  private final Reduction engine;

  RepoMoves(Reduction engine) {
    this.engine = engine;
  }

  /**
   * {@code task} trusting {@code trust} as the git state it obeys; a change found stands no longer.
   */
  public TaskState gitTrusted(TaskState task, GitTrust trust) {
    return engine.step(task, new TaskMove.GitTrusted(trust));
  }

  /**
   * {@code task} with a git change found, kept until a human trusts it; where nothing was trusted
   * yet, nothing is kept.
   */
  public TaskState gitChanged(TaskState task, String changed) {
    return engine.step(task, new TaskMove.GitChanged(changed));
  }

  /**
   * {@code task} whose trusted git state takes in the entries of a repository added to it; where
   * nothing was trusted, it stays so.
   */
  public TaskState gitRepoJoined(TaskState task, GitTrust added) {
    return engine.step(task, new TaskMove.GitRepoJoined(added));
  }

  /** {@code task} with the repository its session needs, or none where the report names none. */
  public TaskState repoAsked(TaskState task, @Nullable String project) {
    return engine.step(
        task, project == null ? new TaskMove.RepoUnasked() : new TaskMove.RepoAsked(project));
  }

  /** {@code task} whose primary is the first repository holding a request; no repository leaves. */
  public TaskState requestHolderFirst(TaskState task) {
    return engine.step(task, new TaskMove.HolderFirst());
  }

  /** {@code task} with {@code repo} added, which ends the request for one. */
  public TaskState repoAttached(TaskState task, TaskRepo repo) {
    return engine.step(task, new TaskMove.RepoAttached(repo));
  }

  /** {@code task} holding {@code repos} in place of the scratch folder it planned in. */
  public TaskState placed(TaskState task, List<TaskRepo> repos, @Nullable String baseBranch) {
    return engine.step(task, new TaskMove.Placed(repos, baseBranch));
  }

  /** {@code task} without {@code project}, its request ended with it; the last repository stays. */
  public TaskState repoLeft(TaskState task, String project, long now) {
    return engine.step(
        task,
        Resolving.resolved(
            task, new TaskMove.RepoLeft(project, RequestPhase.NONE, HostMove.ConflictDrop.NONE)),
        now);
  }

  /** {@code task} without {@code project}, and without the trusted git entries only it held. */
  public TaskState repoLeft(TaskState task, String project, Set<String> trustedOnlyByIt, long now) {
    TaskState left = repoLeft(task, project, now);
    GitTrust trust = left.gate().gitTrust();
    return trust == null || left.repos().size() == task.repos().size()
        ? left
        : engine.step(left, new TaskMove.TrustNarrowed(trustedOnlyByIt));
  }

  public TaskState baseBranchSet(TaskState task, String branch) {
    return engine.step(task, new Bookkeeping.BaseBranchSet(branch));
  }
}
