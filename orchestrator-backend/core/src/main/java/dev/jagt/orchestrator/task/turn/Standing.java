package dev.jagt.orchestrator.task.turn;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

/** Where the task stands, and every move that brought it there. */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
@Builder(toBuilder = true)
public record Standing(
    TaskStatus status,
    @JsonProperty("lastActiveTimestamp") long lastActiveAt,
    @Nullable String message,
    AgentReport report,
    // Append-only, oldest first: every status this task actually moved TO, with when.
    List<StatusChange> history,
    // The last beat of each step in flight, by step id.
    @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, StepBeat> beats,
    // The open claim and the stops owed, which stay until they are written.
    @Nullable Pending pending,
    // How many times each stop was set on this task, lifted or not; empty until the first.
    @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<TaskStop.Trigger, Integer> stopTally) {

  /**
   * The log cannot be unbounded, so the oldest entries drop; the first stays, for it says who
   * opened the task.
   */
  public static final int MAX_HISTORY = 50;

  public Standing {
    history = List.copyOf(history);
    beats = Map.copyOf(beats);
    stopTally = Map.copyOf(stopTally);
  }

  /**
   * {@code event} records a step even when the status is unchanged: true for something DONE to the
   * task, false for a task repeating itself, whose keep-alives would otherwise drown the real
   * transitions.
   */
  public Standing withStatus(TaskStatus to, @Nullable String line, boolean event, long now) {
    List<StatusChange> known = seeded(now);
    boolean record = event || to != status;
    return new Standing(
        to,
        now,
        line,
        report,
        record ? appended(known, new StatusChange(to, now, null)) : known,
        beats,
        pending,
        stopTally);
  }

  /**
   * Something was done to the task that leaves its status where it is: one step in its history,
   * nothing else touched.
   */
  public Standing moveRecorded(long now) {
    return new Standing(
        status,
        lastActiveAt,
        message,
        report,
        appended(seeded(now), new StatusChange(status, now, null)),
        beats,
        pending,
        stopTally);
  }

  public Standing touched(long now) {
    return new Standing(status, now, message, report, seeded(now), beats, pending, stopTally);
  }

  public Standing withReport(AgentReport changed) {
    return toBuilder().report(changed).build();
  }

  /** A headless role's claim the session has not answered yet, or null. */
  public @Nullable PendingClaim claim() {
    return pending == null ? null : pending.claim();
  }

  /** The oldest stop owed, or null. */
  public @Nullable TaskStop pendingStop() {
    return pending == null || pending.owedStops().isEmpty() ? null : pending.owedStops().getFirst();
  }

  public Standing withClaim(@Nullable PendingClaim claim) {
    return withPending(new Pending(claim, owedStops()));
  }

  /** Owes {@code stop} after every stop already owed. */
  public Standing withOwedStop(TaskStop stop) {
    List<TaskStop> owed = new ArrayList<>(owedStops());
    owed.add(stop);
    return withPending(new Pending(claim(), owed));
  }

  /** Drops the oldest stop owed of {@code trigger}; the others stay. */
  public Standing withoutOwedStop(TaskStop.Trigger trigger) {
    List<TaskStop> owed = new ArrayList<>(owedStops());
    owed.stream().filter(stop -> stop.trigger() == trigger).findFirst().ifPresent(owed::remove);
    return withPending(new Pending(claim(), owed));
  }

  /** Counts one more stop of {@code trigger}, which a lift does not take back. */
  public Standing stopped(TaskStop.Trigger trigger) {
    Map<TaskStop.Trigger, Integer> counted = new EnumMap<>(TaskStop.Trigger.class);
    counted.putAll(stopTally);
    counted.merge(trigger, 1, Integer::sum);
    return toBuilder().stopTally(counted).build();
  }

  public Standing withoutOwedStops() {
    return withPending(new Pending(claim(), List.of()));
  }

  /** Every stop owed, oldest first. */
  public List<TaskStop> owedStops() {
    return pending == null ? List.of() : pending.owedStops();
  }

  private Standing withPending(@Nullable Pending changed) {
    return new Standing(status, lastActiveAt, message, report, history, beats, changed, stopTally);
  }

  public Standing withBeat(String step, StepBeat beat) {
    Map<String, StepBeat> changed = new HashMap<>(beats);
    changed.put(step, beat);
    return new Standing(
        status, lastActiveAt, message, report, history, changed, pending, stopTally);
  }

  public Standing withoutBeat(String step) {
    Map<String, StepBeat> changed = new HashMap<>(beats);
    changed.remove(step);
    return new Standing(
        status, lastActiveAt, message, report, history, changed, pending, stopTally);
  }

  /**
   * Stamps who caused the step just taken — separate from taking it, because the transition is
   * built where the work happens and the asker is known only at the entry point.
   */
  public Standing withLastChangeOrigin(ActionOrigin origin) {
    return stamped(step -> step.by(origin));
  }

  /** The checker role behind the step just taken, stamped as its origin is. */
  public Standing withLastChangeRole(String role) {
    return stamped(step -> step.byChecker(role));
  }

  /** The reason the asker gave for the step just taken, stamped as its origin is. */
  public Standing withLastChangeWhy(String why) {
    return stamped(step -> step.because(why));
  }

  /** The tree a ship was pressed on, stamped on the step just taken where that step is the ship. */
  public Standing withLastShipTree(String tree) {
    return stamped(step -> step.status().shipping() ? step.on(tree) : step);
  }

  /**
   * Whether the oldest steps have been dropped, which makes any total over the log a FLOOR, not the
   * figure.
   */
  public boolean historyAtCap() {
    return history.size() >= MAX_HISTORY;
  }

  /** How many times the task went out for review: every entry into CI_POLLING is one round. */
  public int rounds() {
    return (int) history.stream().filter(step -> step.status().pollingCi()).count();
  }

  /**
   * Since when the task has been in its CURRENT status. NOT {@code lastActiveAt}, which a
   * keep-alive bumps.
   */
  public long statusSince() {
    return history.isEmpty() ? lastActiveAt : history.get(history.size() - 1).at();
  }

  /** The digest of the question standing on the task, which the Master's unanswered mark names. */
  public String askedDigest() {
    return Turn.digestOf(message == null ? "" : message);
  }

  /**
   * A task written before history existed is seeded with its current status at the last activity
   * stamp, or {@link #statusSince()} falls back to a stamp every keep-alive bumps.
   */
  private List<StatusChange> seeded(long now) {
    if (!history.isEmpty()) {
      return history;
    }
    long since = lastActiveAt > 0 ? lastActiveAt : now;
    return List.of(new StatusChange(status, since, null));
  }

  private Standing stamped(UnaryOperator<StatusChange> stamp) {
    if (history.isEmpty()) {
      return this;
    }
    List<StatusChange> restamped = new ArrayList<>(history);
    restamped.set(restamped.size() - 1, stamp.apply(restamped.getLast()));
    return new Standing(
        status, lastActiveAt, message, report, restamped, beats, pending, stopTally);
  }

  private static List<StatusChange> appended(List<StatusChange> history, StatusChange change) {
    List<StatusChange> grown = new ArrayList<>(history);
    grown.add(change);
    if (grown.size() > MAX_HISTORY) {
      grown.subList(1, grown.size() - MAX_HISTORY + 1).clear();
    }
    return List.copyOf(grown);
  }

  public static StandingBuilder builder() {
    return new StandingBuilder()
        .status(TaskStatus.NEW)
        .report(AgentReport.PLAIN)
        .history(List.of())
        .beats(Map.of())
        .stopTally(Map.of());
  }

  /** The open claim and the stops owed, oldest first. */
  @JsonIgnoreProperties(ignoreUnknown = true)
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record Pending(
      @Nullable PendingClaim claim,
      @JsonInclude(JsonInclude.Include.NON_EMPTY) @JsonSetter(nulls = Nulls.AS_EMPTY)
          List<TaskStop> owedStops) {

    public Pending {
      owedStops = List.copyOf(owedStops);
    }
  }

  /**
   * A claim a headless role wrote and opened a turn for: the task before and after the claim, and
   * the turn it opened. It stays until the session answers it by moving the task or closing the
   * turn.
   */
  @JsonIgnoreProperties(ignoreUnknown = true)
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record PendingClaim(Saved before, Saved after, Turn turn) {

    /** The status and the stored parts a claim writes, to put the task back or to it. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Saved(
        TaskStatus status,
        @Nullable String message,
        AgentReport report,
        PlanGate planGate,
        boolean planApproved,
        @Nullable Deployment deployment) {

      public static Saved of(TaskState task) {
        return new Saved(
            task.standing().status(),
            task.standing().message(),
            task.standing().report(),
            task.gate().planGate(),
            task.gate().planApproved(),
            task.work().deployment());
      }

      /** The stored parts, written onto {@code task}; its status is the flow's to set. */
      public TaskState restorePartsTo(TaskState task) {
        return task.toBuilder()
            .standing(sb -> sb.report(report))
            .gate(gb -> gb.planGate(planGate).planApproved(planApproved))
            .work(wb -> wb.deployment(deployment))
            .build();
      }
    }
  }

  /** The standing as a file holds it, until {@link #read} makes the one value. */
  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Stored(
      TaskStatus status,
      @JsonProperty("lastActiveTimestamp") long lastActiveAt,
      @Nullable String message,
      @Nullable AgentReport report,
      @Nullable List<StatusChange> history,
      @Nullable Map<String, StepBeat> beats,
      @Nullable Pending pending,
      @Nullable Map<TaskStop.Trigger, Integer> stopTally) {

    public Standing read() {
      return new Standing(
          status,
          lastActiveAt,
          message,
          report == null ? AgentReport.PLAIN : report,
          history == null ? List.of() : history,
          beats == null ? Map.of() : beats,
          pending,
          stopTally == null ? Map.of() : stopTally);
    }
  }
}
