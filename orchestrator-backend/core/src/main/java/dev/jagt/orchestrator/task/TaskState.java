package dev.jagt.orchestrator.task;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.jagt.orchestrator.task.deploy.Checks;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.plan.Holds;
import dev.jagt.orchestrator.task.repo.Repos;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.Round;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.session.Work;
import dev.jagt.orchestrator.task.ticket.Ticket;
import dev.jagt.orchestrator.task.turn.Standing;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;

/**
 * One task, as {@code state.json} holds it.
 *
 * <p>A task works in one or MORE repositories but always in ONE session: {@code repos.get(0)} is
 * where that session runs, and the single-repo accessors answer for it.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TaskState(
    List<TaskRepo> repos,
    @JsonUnwrapped Standing standing,
    @JsonUnwrapped Ticket ticket,
    @JsonUnwrapped Round round,
    @JsonUnwrapped Checks checks,
    @JsonUnwrapped Holds gate,
    @JsonUnwrapped Work work) {

  public TaskState {
    repos = repos == null ? List.of() : List.copyOf(repos);
  }

  /**
   * Reads BOTH shapes: the current one with {@code repos}, and older files with those fields at the
   * top level.
   */
  @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
  static TaskState fromJson(StoredTask stored) {
    return stored.read();
  }

  public TaskStateBuilder toBuilder() {
    return new TaskStateBuilder(this);
  }

  @JsonIgnore
  public Repos placement() {
    return new Repos(repos);
  }

  @JsonIgnore
  public @Nullable String project() {
    return placement().primary().project();
  }

  /** A status move — the ONE place history grows. A new line says nothing about the report. */
  public TaskState withStatus(TaskStatus status, @Nullable String message, long now) {
    return withStatus(status, message, false, now);
  }

  public TaskState withStatus(
      TaskStatus status, @Nullable String message, boolean event, long now) {
    Session session = work.session();
    Session calmed =
        session
            .withQuietSince(0)
            .withHalt(
                session.halt() != null && session.halt().kind() == Session.Halt.Kind.IDLE
                    ? session.halt()
                    : null);
    return withStanding(s -> s.withStatus(status, message, event, now))
        .withWork(w -> w.withSession(calmed));
  }

  /**
   * A NEW review round on one repository's request. The status that follows is not decided here.
   */
  public TaskState withReviewRound(@Nullable String project, String reviewRequestUrl, long now) {
    return relinked(project, reviewRequestUrl, now)
        .standing(standing -> standing.lastActiveAt(now))
        // The polling window is per ROUND, not per request; lastPolledAt=0 means "poll at the next
        // tick".
        .round(round -> round.mrCreatedAt(now).lastPolledAt(0))
        .build();
  }

  /** The single-repo form: the round landed on the repo the agent works in. */
  public TaskState withReviewRound(String reviewRequestUrl, long now) {
    return withReviewRound(project(), reviewRequestUrl, now);
  }

  /**
   * One ship, however many repositories it landed in: every URL goes on its own repo, and the round
   * is recorded ONCE, on the link of the first repo it landed in, the session repo leading; a repo
   * it missed stays unlinked.
   */
  public TaskState withReviewRound(Map<String, String> urlByProject, long now) {
    TaskState linked = withMrUrls(urlByProject, now);
    return repos.stream()
        .map(TaskRepo::project)
        .filter(Objects::nonNull)
        .filter(urlByProject::containsKey)
        .findFirst()
        .map(project ->
            linked.withReviewRound(project, Objects.requireNonNull(urlByProject.get(project)), now))
        .orElse(linked);
  }

  /** Links each repository to its own request WITHOUT recording a round. */
  public TaskState withMrUrls(Map<String, String> urlByProject, long now) {
    TaskState linked = this;
    for (Map.Entry<String, String> request : urlByProject.entrySet()) {
      linked = linked.withMrUrl(request.getKey(), request.getValue(), now);
    }
    return linked;
  }

  public TaskState withStanding(UnaryOperator<Standing> change) {
    Standing changed = change.apply(standing);
    return changed.equals(standing)
        ? this
        : new TaskState(repos, changed, ticket, round, checks, gate, work);
  }

  private TaskState withTicket(UnaryOperator<Ticket> change) {
    Ticket changed = change.apply(ticket);
    return changed.equals(ticket)
        ? this
        : new TaskState(repos, standing, changed, round, checks, gate, work);
  }

  public TaskState withRound(UnaryOperator<Round> change) {
    Round changed = change.apply(round);
    return changed.equals(round)
        ? this
        : new TaskState(repos, standing, ticket, changed, checks, gate, work);
  }

  public TaskState withChecks(UnaryOperator<Checks> change) {
    Checks changed = change.apply(checks);
    return changed.equals(checks)
        ? this
        : new TaskState(repos, standing, ticket, round, changed, gate, work);
  }

  public TaskState withGate(UnaryOperator<Holds> change) {
    Holds changed = change.apply(gate);
    return changed.equals(gate)
        ? this
        : new TaskState(repos, standing, ticket, round, checks, changed, work);
  }

  public TaskState withWork(UnaryOperator<Work> change) {
    Work changed = change.apply(work);
    return changed.equals(work)
        ? this
        : new TaskState(repos, standing, ticket, round, checks, gate, changed);
  }

  public TaskState withInfraRetries(List<InfraRetry> retries) {
    return toBuilder().checks(cb -> cb.infraRetries(retries)).build();
  }

  /** The status and the stored parts a claim writes. */
  public Standing.PendingClaim.Saved saved() {
    return new Standing.PendingClaim.Saved(
        standing.status(),
        standing.message(),
        standing.report(),
        gate.planGate(),
        gate.planApproved(),
        work.deployment());
  }

  /** The status, line and deployment {@code read} had, written back as one move. */
  public TaskState restoredFrom(TaskState read, long now) {
    return withStatus(read.standing.status(), read.standing.message(), now).toBuilder()
        .standing(sb -> sb.report(read.standing.report()))
        .gate(gb -> gb.planGate(read.gate.planGate()).planApproved(read.gate.planApproved()))
        .work(wb -> wb.deployment(read.work.deployment()))
        .build();
  }

  /** The status and stored parts {@code saved} holds, written back as one move. */
  public TaskState restoredFrom(Standing.PendingClaim.Saved saved, long now) {
    return withStatus(saved.status(), saved.message(), now).toBuilder()
        .standing(sb -> sb.report(saved.report()))
        .gate(gb -> gb.planGate(saved.planGate()).planApproved(saved.planApproved()))
        .work(wb -> wb.deployment(saved.deployment()))
        .build();
  }

  public TaskState withMrUrl(@Nullable String project, String mrUrl, long now) {
    return relinked(project, mrUrl, now).build();
  }

  public TaskState withMrUrl(String mrUrl, long now) {
    TaskState linked = toBuilder().mrUrl(mrUrl).build();
    return linked.repos.equals(repos)
        ? this
        : linked.toBuilder().round(rb -> rb.requestOpenedAt(now)).build();
  }

  /**
   * Points one repository at a request, dropping every answer a read gave about the old one and
   * stamping the new one as opened NOW — a request reaches here only as it is being opened. A
   * {@code resume} adopting somebody else's request is linked through the builder instead, and
   * keeps its unknown age.
   */
  private TaskStateBuilder relinked(@Nullable String project, String mrUrl, long now) {
    List<TaskRepo> repos = mapRepo(project, repo -> repo.withMrUrl(mrUrl));
    if (repos.equals(this.repos)) {
      return toBuilder().repos(repos);
    }
    return toBuilder().repos(repos).round(rb -> rb.requestOpenedAt(now));
  }

  /** {@code project} holding no request, its read answers gone with it. */
  public TaskState withoutRequest(String project) {
    return toBuilder().repos(mapRepo(project, repo -> repo.withMrUrl(null))).build();
  }

  public TaskState withMerged(String project, boolean merged) {
    return toBuilder().repos(mapRepo(project, repo -> repo.withMerged(merged))).build();
  }

  public TaskState withMergedByHost(String project) {
    return toBuilder().repos(mapRepo(project, TaskRepo::withMergedByHost)).build();
  }

  public TaskState withRemoteUrl(String project, String remoteUrl) {
    return toBuilder().repos(mapRepo(project, repo -> repo.withRemoteUrl(remoteUrl))).build();
  }

  /** A null project key means the primary repo. */
  private List<TaskRepo> mapRepo(@Nullable String project, UnaryOperator<TaskRepo> change) {
    List<TaskRepo> updated = new ArrayList<>(repos.size());
    for (TaskRepo repo : repos) {
      boolean matches =
          project == null ? repo.equals(placement().primary()) : project.equals(repo.project());
      updated.add(matches ? change.apply(repo) : repo);
    }
    return List.copyOf(updated);
  }

  /** The stop cleared and the trail counting anew from {@code now}. */
  public TaskState lifted(long now) {
    return withRound(r -> r.lifted(now)).withWork(Work::lifted);
  }

  /** Adds the repository the session asked for, which ends the request. */
  public TaskState withRepo(TaskRepo repo) {
    List<TaskRepo> grown = new ArrayList<>(repos);
    grown.add(repo);
    return toBuilder().repos(grown).work(wb -> wb.repoRequest(null)).build();
  }

  public TaskState withoutRepo(String project) {
    if (!placement().canLose(project)) {
      return this;
    }
    return toBuilder()
        .repos(repos.stream().filter(repo -> !project.equals(repo.project())).toList())
        .build();
  }

  public TaskState withBaseBranch(String baseBranch) {
    return withTicket(t -> t.withBaseBranch(baseBranch));
  }
}
