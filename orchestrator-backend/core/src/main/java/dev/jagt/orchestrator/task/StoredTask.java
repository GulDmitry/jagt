package dev.jagt.orchestrator.task;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.jagt.orchestrator.task.deploy.Checks;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.plan.Holds;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.Round;
import dev.jagt.orchestrator.task.review.RoundTrail;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.session.Work;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.ticket.Ticket;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.HumanWait;
import dev.jagt.orchestrator.task.turn.RoleRecord;
import dev.jagt.orchestrator.task.turn.Standing;
import dev.jagt.orchestrator.task.turn.StatusChange;
import dev.jagt.orchestrator.task.turn.StepBeat;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * A task as a file holds it, the current keys and every older one, until {@link #read()} makes the
 * one value.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
record StoredTask(
    @JsonUnwrapped Placement placement,
    @JsonUnwrapped ReadStanding standing,
    @JsonUnwrapped Ticket ticket,
    @JsonUnwrapped Round round,
    @JsonUnwrapped ReadChecks checks,
    @JsonUnwrapped Holds gate,
    @JsonUnwrapped ReadWork work,
    @JsonUnwrapped Unmigrated unmigrated) {

  TaskState read() {
    return new TaskState(
        placement.repos() == null ? List.of() : placement.repos(),
        migratedStanding(),
        ticket,
        migratedRound(),
        migratedChecks(),
        gate,
        migratedWork());
  }

  private Standing migratedStanding() {
    AgentReport stored = standing.report();
    List<StatusChange> history = standing.history();
    @Nullable Map<String, StepBeat> beats = standing.beats();
    return new Standing(
        standing.status(),
        standing.lastActiveAt(),
        standing.message(),
        stored == null ? AgentReport.PLAIN : stored,
        history == null ? List.of() : history,
        beats == null ? Map.of() : beats,
        standing.pending());
  }

  private Round migratedRound() {
    return new Round(
        round.mrCreatedAt(),
        round.requestOpenedAt(),
        round.lastPolledAt(),
        round.autoReview(),
        round.approved(),
        round.told(),
        Loop.trail(round.trail(), unmigrated.loop()),
        round.untaken());
  }

  private Checks migratedChecks() {
    List<InfraRetry> infraRetries = checks.infraRetries();
    return new Checks(
        checks.pipelineStatus(),
        unreadOf(checks.checksUnread(), unmigrated.pipelineUnread()),
        checks.checksTip(),
        checks.headTip(),
        infraRetries == null ? List.of() : infraRetries,
        checks.pipelineUrl(),
        checks.unverified() == null ? List.of() : checks.unverified(),
        checks.unresolvedThreads());
  }

  private Work migratedWork() {
    List<HumanWait> waits = work.waits();
    return new Work(
        Session.migrated(work.session(), unmigrated.silentSince()),
        work.turn(),
        waits == null ? List.of() : waits,
        Loop.stop(work.stop(), unmigrated.loop()),
        work.repoRequest(),
        work.deployment(),
        work.roles() == null ? Map.of() : work.roles(),
        work.master());
  }

  /** Flagged without a stamp, so it never counts toward a stop. */
  private static List<ChecksUnread> unreadOf(
      @Nullable List<ChecksUnread> checksUnread, @Nullable Boolean flagged) {
    if (checksUnread != null) {
      return checksUnread;
    }
    return Boolean.TRUE.equals(flagged) ? List.of(new ChecksUnread(0, "")) : List.of();
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  record Placement(@Nullable List<TaskRepo> repos) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  record ReadStanding(
      TaskStatus status,
      @JsonProperty("lastActiveTimestamp") long lastActiveAt,
      @Nullable String message,
      @Nullable AgentReport report,
      @Nullable List<StatusChange> history,
      @Nullable Map<String, StepBeat> beats,
      Standing.@Nullable Pending pending) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  record ReadChecks(
      @Nullable String pipelineStatus,
      // A file written before the reads were kept holds only whether the newest one failed.
      @Nullable List<ChecksUnread> checksUnread,
      @Nullable String checksTip,
      @Nullable String headTip,
      @Nullable List<InfraRetry> infraRetries,
      @Nullable String pipelineUrl,
      @Nullable List<String> unverified,
      @Nullable Integer unresolvedThreads) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  record ReadWork(
      @Nullable Session session,
      @Nullable Turn turn,
      @Nullable List<HumanWait> waits,
      @Nullable TaskStop stop,
      @Nullable String repoRequest,
      @Nullable Deployment deployment,
      @Nullable Map<String, RoleRecord> roles,
      @Nullable Master master) {}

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

    static @Nullable RoundTrail trail(@Nullable RoundTrail trail, @Nullable Loop loop) {
      return trail != null || loop == null ? trail : new RoundTrail(loop.rounds(), loop.since());
    }

    static @Nullable TaskStop stop(@Nullable TaskStop stop, @Nullable Loop loop) {
      return stop != null || loop == null ? stop : loop.stop();
    }
  }
}
