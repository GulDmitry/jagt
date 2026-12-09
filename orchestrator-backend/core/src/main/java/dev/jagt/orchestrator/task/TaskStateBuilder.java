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
  private final TicketBuilder ticket = Ticket.builder();
  private final RoundBuilder round = Round.builder();
  private final ChecksBuilder checks = Checks.builder();
  private final HoldsBuilder gate = Holds.builder();
  private final WorkBuilder work = Work.builder();

  private TaskStateBuilder(List<TaskRepo> repos, TaskStatus status) {
    this.repos = repos;
    this.standing = Standing.builder().status(status).history(List.of(opened(status, 0L)));
  }

  public static TaskStateBuilder of(
      @Nullable String project, @Nullable String worktreePath, TaskStatus status) {
    return new TaskStateBuilder(List.of(TaskRepo.of(project, worktreePath)), status);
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
    return new TaskState(
        repos,
        stamped(standing.build()),
        ticket.build(),
        round.build(),
        checks.build(),
        gate.build(),
        work.build());
  }

  private static StatusChange opened(TaskStatus status, long at) {
    return new StatusChange(status, at, null);
  }

  private static Standing stamped(Standing built) {
    List<StatusChange> unset = List.of(opened(built.status(), 0L));
    return built.history().equals(unset)
        ? built.toBuilder().history(List.of(opened(built.status(), built.lastActiveAt()))).build()
        : built;
  }
}
