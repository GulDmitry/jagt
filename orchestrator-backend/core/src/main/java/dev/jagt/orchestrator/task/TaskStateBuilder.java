package dev.jagt.orchestrator.task;

import dev.jagt.orchestrator.task.deploy.Checks;
import dev.jagt.orchestrator.task.deploy.Checks.ChecksBuilder;
import dev.jagt.orchestrator.task.plan.Holds;
import dev.jagt.orchestrator.task.plan.Holds.HoldsBuilder;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.Round;
import dev.jagt.orchestrator.task.review.Round.RoundBuilder;
import dev.jagt.orchestrator.task.session.Work;
import dev.jagt.orchestrator.task.session.Work.WorkBuilder;
import dev.jagt.orchestrator.task.ticket.Ticket;
import dev.jagt.orchestrator.task.ticket.Ticket.TicketBuilder;
import dev.jagt.orchestrator.task.turn.Standing;
import dev.jagt.orchestrator.task.turn.Standing.StandingBuilder;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/** Builds a {@link TaskState} from its repositories and one builder per sub-record. */
public final class TaskStateBuilder {
  private List<TaskRepo> repos;
  private final StandingBuilder standing;
  private final TicketBuilder ticket;
  private final RoundBuilder round;
  private final ChecksBuilder checks;
  private final HoldsBuilder gate;
  private final WorkBuilder work;

  private TaskStateBuilder(
      List<TaskRepo> repos,
      StandingBuilder standing,
      TicketBuilder ticket,
      RoundBuilder round,
      ChecksBuilder checks,
      HoldsBuilder gate,
      WorkBuilder work) {
    this.repos = repos;
    this.standing = standing;
    this.ticket = ticket;
    this.round = round;
    this.checks = checks;
    this.gate = gate;
    this.work = work;
  }

  TaskStateBuilder(TaskState state) {
    this(
        state.repos(),
        state.standing().toBuilder(),
        state.ticket().toBuilder(),
        state.round().toBuilder(),
        state.checks().toBuilder(),
        state.gate().toBuilder(),
        state.work().toBuilder());
  }

  public static TaskStateBuilder of(
      @Nullable String project, @Nullable String worktreePath, TaskStatus status) {
    return new TaskStateBuilder(
        List.of(TaskRepo.of(project, worktreePath)),
        Standing.builder().status(status).history(List.of(new StatusChange(status, 0L, null))),
        Ticket.builder(),
        Round.builder(),
        Checks.builder(),
        Holds.builder(),
        Work.builder());
  }

  public TaskStateBuilder repos(List<TaskRepo> repos) {
    this.repos = repos;
    return this;
  }

  /** Writes the FIRST repo. */
  public TaskStateBuilder mrUrl(@Nullable String mrUrl) {
    List<TaskRepo> updated = new ArrayList<>(repos);
    updated.set(0, updated.get(0).withMrUrl(mrUrl));
    repos = List.copyOf(updated);
    return this;
  }

  public TaskStateBuilder standing(Consumer<StandingBuilder> change) {
    change.accept(standing);
    return this;
  }

  public TaskStateBuilder ticket(Consumer<TicketBuilder> change) {
    change.accept(ticket);
    return this;
  }

  public TaskStateBuilder round(Consumer<RoundBuilder> change) {
    change.accept(round);
    return this;
  }

  public TaskStateBuilder checks(Consumer<ChecksBuilder> change) {
    change.accept(checks);
    return this;
  }

  public TaskStateBuilder gate(Consumer<HoldsBuilder> change) {
    change.accept(gate);
    return this;
  }

  public TaskStateBuilder work(Consumer<WorkBuilder> change) {
    change.accept(work);
    return this;
  }

  public TaskState build() {
    Standing built = standing.build();
    boolean unstamped = built.history().equals(List.of(new StatusChange(built.status(), 0L, null)));
    return new TaskState(
        repos,
        unstamped
            ? built.toBuilder()
                .history(List.of(new StatusChange(built.status(), built.lastActiveAt(), null)))
                .build()
            : built,
        ticket.build(),
        round.build(),
        checks.build(),
        gate.build(),
        work.build());
  }
}
