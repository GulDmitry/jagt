package dev.jagt.orchestrator.task;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.jagt.orchestrator.task.deploy.StoredChecks;
import dev.jagt.orchestrator.task.plan.Holds;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.Round;
import dev.jagt.orchestrator.task.review.RoundTrail;
import dev.jagt.orchestrator.task.session.StoredWork;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.ticket.Ticket;
import dev.jagt.orchestrator.task.turn.Standing;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A task as a file holds it, the current keys and every older one, until {@link #read()} makes the
 * one value.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
record StoredTask(
    @JsonUnwrapped Placement placement,
    @JsonUnwrapped Standing.Stored standing,
    @JsonUnwrapped Ticket ticket,
    @JsonUnwrapped Round round,
    @JsonUnwrapped StoredChecks checks,
    @JsonUnwrapped Holds gate,
    @JsonUnwrapped StoredWork work,
    @JsonUnwrapped Unmigrated unmigrated) {

  TaskState read() {
    TaskStop legacyStop = unmigrated.loop() == null ? null : unmigrated.loop().stop();
    return new TaskState(
        placement.repos() == null ? List.of() : placement.repos(),
        standing.read(),
        ticket,
        round.migrated(unmigrated.loop() == null ? null : unmigrated.loop().asTrail()),
        checks.read(unmigrated.pipelineUnread()),
        gate,
        work.read(unmigrated.silentSince(), legacyStop));
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  record Placement(@Nullable List<TaskRepo> repos) {}

  /**
   * What only a file written before the current shape holds, each read once and rewritten where it
   * now lives.
   */
  @JsonIgnoreProperties(ignoreUnknown = true)
  record Unmigrated(
      // Rewritten as the session's quiet.
      @Nullable Long silentSince,
      @Nullable Boolean pipelineUnread,
      // Rewritten as the trail and the stop.
      @Nullable Loop loop) {}

  record Loop(List<RoundTrail.Round> rounds, long since, @Nullable TaskStop stop) {

    RoundTrail asTrail() {
      return new RoundTrail(rounds, since);
    }
  }
}
