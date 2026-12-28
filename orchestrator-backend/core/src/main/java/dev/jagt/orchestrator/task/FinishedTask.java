package dev.jagt.orchestrator.task;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.jagt.orchestrator.task.session.Session.StartRung;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import dev.jagt.orchestrator.task.stop.TaskStop.Trigger;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.HumanWait;
import dev.jagt.orchestrator.task.turn.StatusChange;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Map;
import lombok.AccessLevel;
import lombok.With;
import org.jspecify.annotations.Nullable;

/**
 * What a task left behind after `done` removed it. The status log is kept whole rather than
 * summarised: whatever is later asked of finished work — how long a phase took, how many rounds it
 * cost — is computable from it, and a number this record did not think to store cannot be
 * recovered.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FinishedTask(
    @JsonUnwrapped Identity identity,
    long finishedAt,
    @JsonUnwrapped Spend spend,
    @JsonUnwrapped Course course,
    // The session logs the agent spend was read from; the copies under the archive where it keeps
    // them.
    @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> transcripts,
    @JsonUnwrapped Stamp stamp) {

  public FinishedTask {
    transcripts = transcripts == null ? List.of() : List.copyOf(transcripts);
    stamp = stamp == null ? Stamp.none() : stamp;
  }

  public FinishedTask withTranscripts(List<String> archived) {
    return new FinishedTask(identity, finishedAt, spend, course, archived, stamp);
  }

  public FinishedTask withStamp(Stamp stamped) {
    return new FinishedTask(identity, finishedAt, spend, course, transcripts, stamped);
  }

  public static FinishedTask of(String id, TaskState task, long finishedAt) {
    return of(id, task, finishedAt, null);
  }

  public static FinishedTask of(
      String id, TaskState task, long finishedAt, @Nullable String masterVerdict) {
    return new FinishedTask(
        new Identity(
            id,
            task.ticket().alias(),
            task.ticket().title(),
            task.placement().projects(),
            task.ticket().ticketUrl(),
            task.ticket().trackerType()),
        finishedAt,
        new Spend(
            task.gate().totalUsage().total(),
            task.gate().agentSpendOrNone().usageOrNone().isNone()
                ? null
                : task.gate().totalUsage().costUsd(),
            countedOrNull(task.gate().usageOrNone()),
            countedOrNull(task.gate().agentSpendOrNone().usageOrNone())),
        new Course(
            task.standing().history(),
            task.standing().rounds(),
            task.checks().read(),
            task.gate().refusals(),
            HumanWait.endedAt(task.work().waits(), finishedAt),
            masterVerdict,
            task.work().session().rung(),
            task.standing().stopTally()),
        List.copyOf(task.gate().agentSpendOrNone().marks().keySet()),
        Stamp.none());
  }

  private static @Nullable TokenUsage countedOrNull(TokenUsage usage) {
    return usage.isNone() ? null : usage;
  }

  /**
   * Whether the reviewer read this task at all; every comparison below is over these and no others.
   */
  public boolean judged() {
    return course.masterVerdict() != null && !course.masterVerdict().isBlank();
  }

  /** The one word that means it passed; every other ending was a round going back. */
  public boolean passed() {
    return "ready"
        .equalsIgnoreCase(course.masterVerdict() == null ? "" : course.masterVerdict().strip());
  }

  /** A question judged nothing, so whatever you did after it cannot disagree with it. */
  public boolean asked() {
    return "question"
        .equalsIgnoreCase(course.masterVerdict() == null ? "" : course.masterVerdict().strip());
  }

  /**
   * Who opened it, which is who chose its repository; null for a task opened before origins were
   * stamped.
   */
  public @Nullable ActionOrigin openedBy() {
    return course.history().isEmpty() ? null : course.history().get(0).origin();
  }

  /** The reviewer passed it and you took it back out. */
  public boolean passedThenReverted() {
    return passed() && reached(TaskStatus.REVERTED);
  }

  /** The reviewer failed it and you deployed it anyway. */
  public boolean failedThenDeployed() {
    return judged() && !passed() && !asked() && judgedBefore(TaskStatus.DEPLOYED);
  }

  /** Whether the last round judged came back before the task first reached {@code status}. */
  public boolean judgedBefore(TaskStatus status) {
    int judged = -1;
    int reachedAt = -1;
    for (int i = 0; i < course.history().size(); i++) {
      TaskStatus step = course.history().get(i).status();
      if (step.awaitsReview()) {
        judged = i;
      }
      if (step == status && reachedAt < 0) {
        reachedAt = i;
      }
    }
    return reachedAt >= 0 && judged < reachedAt;
  }

  /**
   * Whether the task ever stood in this status, which is how a claim about it is checked against
   * what it did.
   */
  public boolean reached(TaskStatus status) {
    return course.history().stream().anyMatch(step -> step.status() == status);
  }

  /**
   * Whether where this task was done can be LEARNED from. A human chose the repository, or the work
   * reached the shared branch from it — a routing nothing confirmed is the router's own guess
   * coming back as a lesson.
   */
  public boolean routingWorthLearningFrom() {
    return identity.projects().size() == 1
        && (openedBy() != ActionOrigin.TRACKER || reached(TaskStatus.DEPLOYED));
  }

  /**
   * From the first step it took to the moment it was retired; zero where nothing was ever recorded.
   */
  public long tookMillis() {
    return course.history().isEmpty() ? 0 : finishedAt - course.history().get(0).at();
  }

  @With
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record Identity(
      String id,
      @Nullable String alias,
      @Nullable String title,
      List<String> projects,
      @Nullable String ticketUrl,
      // The tracker's type for the ticket, null where the tracker named none.
      @With(AccessLevel.NONE) @Nullable String type) {}

  @With
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record Spend(
      long tokens,
      // List price of the agent session plus jagt's own reads of this task, or null where the
      // session's spend was never read.
      @Nullable Double costUsd,
      // The task's own reads and the agent sessions' spend apart, null where nothing was counted.
      @Nullable TokenUsage usage,
      @Nullable TokenUsage agentUsage) {

    /** Whether a call of an unpriced model is missing from {@code costUsd}. */
    @JsonIgnore
    public boolean costIsLowerBound() {
      return costUsd != null && (lowerBound(usage) || lowerBound(agentUsage));
    }

    private static boolean lowerBound(@Nullable TokenUsage tokens) {
      return tokens != null && tokens.costIsLowerBound();
    }
  }

  @With
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record Course(
      List<StatusChange> history,
      int rounds,
      // The host's last word on the checks, or null if nothing ever read one.
      @Nullable String checks,
      @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<RefusalKind, Integer> refusals,
      // The stretches the human held the turn: when, until when, and why.
      @JsonInclude(JsonInclude.Include.NON_EMPTY) List<HumanWait> waits,
      // What the unattended reviewer concluded last, or null where nothing judged this task.
      @Nullable String masterVerdict,
      // The rung the session started on, or null where no start was recorded.
      @With(AccessLevel.NONE) @Nullable StartRung startRung,
      // How many times each stop was set on the task, lifted or not.
      @With(AccessLevel.NONE) @JsonInclude(JsonInclude.Include.NON_EMPTY)
          Map<Trigger, Integer> stops) {

    public Course {
      stops = stops == null ? Map.of() : Map.copyOf(stops);
      refusals = refusals == null ? Map.of() : Map.copyOf(refusals);
      waits = waits == null ? List.of() : List.copyOf(waits);
    }
  }

  /**
   * The versions a task ran under when `done` retired it: the digest of each role's brief in force,
   * by role id, and the Master's model, null where it inherits the CLI's. A row written before
   * stamps reads as none.
   */
  @JsonIgnoreProperties(ignoreUnknown = true)
  @JsonInclude(JsonInclude.Include.NON_EMPTY)
  public record Stamp(Map<String, String> briefs, @Nullable String masterModel) {

    public Stamp {
      briefs = briefs == null ? Map.of() : Map.copyOf(briefs);
    }

    public static Stamp none() {
      return new Stamp(Map.of(), null);
    }

    /** The digest of a role's brief, blank where none was stamped. */
    public String brief(String role) {
      return briefs.getOrDefault(role, "");
    }

    /** What the Master judged under, as one phrase; `unstamped` for a row with no stamp. */
    @JsonIgnore
    public String judgedUnder() {
      if (briefs.isEmpty() && masterModel == null) {
        return "unstamped";
      }
      return "master brief %s, model %s"
          .formatted(
              brief("master").isEmpty() ? "unknown" : brief("master"),
              masterModel == null ? "inherited" : masterModel);
    }
  }
}
