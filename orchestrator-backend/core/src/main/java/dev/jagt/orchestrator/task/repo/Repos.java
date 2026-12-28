package dev.jagt.orchestrator.task.repo;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;

/** A task's repositories in order; the first is where its session runs. */
public record Repos(List<TaskRepo> all) {

  public Repos {
    all = all == null ? List.of() : List.copyOf(all);
  }

  public TaskRepo primary() {
    return all.isEmpty() ? TaskRepo.of(null, null) : all.get(0);
  }

  /** Holds no repository yet: it plans in a scratch folder. */
  public boolean unplaced() {
    return projects().isEmpty();
  }

  public @Nullable String worktreePath() {
    return primary().worktreePath();
  }

  public @Nullable String remoteUrl() {
    return primary().remoteUrl();
  }

  /**
   * The primary repo's request, else the first repo's that has one; a multi-repo task has one per
   * repo.
   */
  public @Nullable String mrUrl() {
    return primary().mrUrl() != null
        ? primary().mrUrl()
        : all.stream().map(TaskRepo::mrUrl).filter(Objects::nonNull).findFirst().orElse(null);
  }

  /** The request {@link #mrUrl()} names, or none where no repository holds one. */
  public RecordedRequest recorded() {
    String url = mrUrl();
    return url == null || url.isBlank()
        ? new RecordedRequest.None()
        : new RecordedRequest.Recorded(url);
  }

  public List<String> projects() {
    return all.stream().map(TaskRepo::project).filter(p -> p != null && !p.isBlank()).toList();
  }

  public Optional<TaskRepo> repo(String project) {
    return all.stream().filter(r -> r.project() != null && r.project().equals(project)).findFirst();
  }

  /** Empty when that project is not one of the task's, or holds no request yet. */
  public Optional<String> reviewRequestOf(String project) {
    return all.stream()
        .filter(repo -> repo.project() != null && repo.project().equals(project))
        .map(TaskRepo::mrUrl)
        .filter(url -> url != null && !url.isBlank())
        .findFirst();
  }

  /** Every repository's request URL, in order of the URLs. */
  public List<String> requests() {
    return all.stream()
        .map(TaskRepo::mrUrl)
        .filter(url -> url != null && !url.isBlank())
        .sorted()
        .toList();
  }

  /** True when ANY of the repos has a review request open. */
  public boolean hasReviewRequest() {
    return all.stream().anyMatch(TaskRepo::hasReviewRequest);
  }

  /**
   * True when every repository has a request and git found each one inside its target: nothing is
   * left to ship.
   */
  public boolean requestsMerged() {
    return all.stream().allMatch(repo -> repo.hasReviewRequest() && repo.wasMerged());
  }

  /** The task's last repository stays, whatever it holds. */
  public boolean canLose(String project) {
    return all.size() > 1 && repo(project).isPresent();
  }

  /** A null project key means the primary repo. */
  public Repos mapRepo(@Nullable String project, UnaryOperator<TaskRepo> change) {
    List<TaskRepo> updated = new ArrayList<>(all.size());
    for (TaskRepo repo : all) {
      boolean matches = project == null ? repo.equals(primary()) : project.equals(repo.project());
      updated.add(matches ? change.apply(repo) : repo);
    }
    return new Repos(updated);
  }

  public Repos withMerged(String project, boolean merged) {
    return mapRepo(project, repo -> repo.withMerged(merged));
  }

  public Repos withMergedByHost(String project) {
    return mapRepo(project, TaskRepo::withMergedByHost);
  }

  public Repos withoutRepo(String project) {
    return canLose(project)
        ? new Repos(all.stream().filter(repo -> !project.equals(repo.project())).toList())
        : this;
  }

  public Repos withAttached(TaskRepo repo) {
    List<TaskRepo> grown = new ArrayList<>(all);
    grown.add(repo);
    return new Repos(grown);
  }

  public boolean isPrimary(String project) {
    return project.equals(primary().project());
  }

  /**
   * The repositories with the first one holding a request leading; none holding one leaves them.
   */
  public List<TaskRepo> holderFirst() {
    TaskRepo holder = all.stream().filter(TaskRepo::hasReviewRequest).findFirst().orElse(null);
    if (holder == null || holder.equals(primary())) {
      return all;
    }
    List<TaskRepo> reordered = new ArrayList<>(all);
    reordered.remove(holder);
    reordered.add(0, holder);
    return List.copyOf(reordered);
  }

  /** Whether jagt has recorded a request for a task: only a recorded one may be reasoned from. */
  public sealed interface RecordedRequest {

    /** The request jagt recorded, at {@code url}. */
    record Recorded(String url) implements RecordedRequest {}

    /** No request is recorded, whatever a session said of one. */
    record None() implements RecordedRequest {}
  }
}
