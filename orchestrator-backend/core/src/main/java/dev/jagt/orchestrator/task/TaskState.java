package dev.jagt.orchestrator.task;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.jagt.orchestrator.task.deploy.Checks;
import dev.jagt.orchestrator.task.instruction.Instructions;
import dev.jagt.orchestrator.task.plan.Holds;
import dev.jagt.orchestrator.task.repo.Repos;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.Requests;
import dev.jagt.orchestrator.task.review.Round;
import dev.jagt.orchestrator.task.session.Work;
import dev.jagt.orchestrator.task.ticket.Ticket;
import dev.jagt.orchestrator.task.turn.Standing;
import java.util.List;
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
    @JsonUnwrapped Work work,
    @JsonUnwrapped Instructions instructions) {

  public TaskState {
    repos = repos == null ? List.of() : List.copyOf(repos);
    instructions = instructions == null ? Instructions.none() : instructions;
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
    return withStanding(s -> s.withStatus(status, message, event, now)).withWork(Work::afterMove);
  }

  public TaskState withStanding(UnaryOperator<Standing> change) {
    Standing changed = change.apply(standing);
    return changed.equals(standing)
        ? this
        : new TaskState(repos, changed, ticket, round, checks, gate, work, instructions);
  }

  public TaskState withTicket(UnaryOperator<Ticket> change) {
    Ticket changed = change.apply(ticket);
    return changed.equals(ticket)
        ? this
        : new TaskState(repos, standing, changed, round, checks, gate, work, instructions);
  }

  public TaskState withRepos(UnaryOperator<Repos> change) {
    List<TaskRepo> changed = change.apply(placement()).all();
    return changed.equals(repos)
        ? this
        : new TaskState(changed, standing, ticket, round, checks, gate, work, instructions);
  }

  public TaskState withRound(UnaryOperator<Round> change) {
    Round changed = change.apply(round);
    return changed.equals(round)
        ? this
        : new TaskState(repos, standing, ticket, changed, checks, gate, work, instructions);
  }

  public TaskState withChecks(UnaryOperator<Checks> change) {
    Checks changed = change.apply(checks);
    return changed.equals(checks)
        ? this
        : new TaskState(repos, standing, ticket, round, changed, gate, work, instructions);
  }

  public TaskState withGate(UnaryOperator<Holds> change) {
    Holds changed = change.apply(gate);
    return changed.equals(gate)
        ? this
        : new TaskState(repos, standing, ticket, round, checks, changed, work, instructions);
  }

  public TaskState withWork(UnaryOperator<Work> change) {
    Work changed = change.apply(work);
    return changed.equals(work)
        ? this
        : new TaskState(repos, standing, ticket, round, checks, gate, changed, instructions);
  }

  public TaskState withInstructions(UnaryOperator<Instructions> change) {
    Instructions changed = change.apply(instructions);
    return changed.equals(instructions)
        ? this
        : new TaskState(repos, standing, ticket, round, checks, gate, work, changed);
  }

  public TaskState withRequests(UnaryOperator<Requests> change) {
    Requests changed = change.apply(new Requests(placement(), round));
    return changed.repos().all().equals(repos) && changed.round().equals(round)
        ? this
        : new TaskState(
            changed.repos().all(),
            standing,
            ticket,
            changed.round(),
            checks,
            gate,
            work,
            instructions);
  }

  /** The stop cleared and the trail counting anew from {@code now}. */
  public TaskState lifted(long now) {
    return withRound(r -> r.lifted(now)).withWork(Work::lifted);
  }

  /** Adds the repository the session asked for, which ends the request. */
  public TaskState withRepo(TaskRepo repo) {
    return withRepos(r -> r.withAttached(repo)).withWork(w -> w.withRepoRequest(null));
  }
}
