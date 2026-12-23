package dev.jagt.orchestrator.task.review;

import dev.jagt.orchestrator.task.repo.Repos;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** The requests a task's repositories hold and the review round on them, moved together. */
public record Requests(Repos repos, Round round) {

  /**
   * Points one repository at a request, dropping every answer a read gave about the old one and
   * stamping the new one as opened NOW: a request reaches here only as it is being opened. A {@code
   * resume} adopting somebody else's request is linked through the builder instead, and keeps its
   * unknown age.
   */
  public Requests withMrUrl(@Nullable String project, String mrUrl, long now) {
    Repos linked = repos.mapRepo(project, repo -> repo.withMrUrl(mrUrl));
    return linked.equals(repos)
        ? this
        : new Requests(linked, round.toBuilder().requestOpenedAt(now).build());
  }

  /** The single-repo form: the request lands on the repo the agent works in. */
  public Requests withMrUrl(String mrUrl, long now) {
    return withMrUrl(null, mrUrl, now);
  }

  /** Links each repository to its own request WITHOUT recording a round. */
  public Requests withMrUrls(Map<String, String> urlByProject, long now) {
    Requests linked = this;
    for (Map.Entry<String, String> request : urlByProject.entrySet()) {
      linked = linked.withMrUrl(request.getKey(), request.getValue(), now);
    }
    return linked;
  }

  /** A NEW review round on one repository's request. */
  public Requests withReviewRound(@Nullable String project, String reviewRequestUrl, long now) {
    Requests linked = withMrUrl(project, reviewRequestUrl, now);
    // The polling window is per ROUND, not per request; lastPolledAt=0 means "poll at the next
    // tick".
    return new Requests(
        linked.repos, linked.round.toBuilder().mrCreatedAt(now).lastPolledAt(0).build());
  }

  /** The single-repo form: the round landed on the repo the agent works in. */
  public Requests withReviewRound(String reviewRequestUrl, long now) {
    return withReviewRound(repos.primary().project(), reviewRequestUrl, now);
  }

  /**
   * One ship, however many repositories it landed in: every URL goes on its own repo, and the round
   * is recorded ONCE, on the link of the first repo it landed in, the session repo leading; a repo
   * it missed stays unlinked.
   */
  public Requests withReviewRound(Map<String, String> urlByProject, long now) {
    Requests linked = withMrUrls(urlByProject, now);
    return repos.all().stream()
        .map(TaskRepo::project)
        .filter(Objects::nonNull)
        .filter(urlByProject::containsKey)
        .findFirst()
        .map(project ->
            linked.withReviewRound(project, Objects.requireNonNull(urlByProject.get(project)), now))
        .orElse(linked);
  }

  /** {@code project} holding no request, its read answers gone with it. */
  public Requests withoutRequest(String project) {
    return new Requests(repos.mapRepo(project, repo -> repo.withMrUrl(null)), round);
  }
}
