package dev.jagt.orchestrator.task.stop;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/**
 * Why jagt stopped a task for the human, and when; a human's lift clears it, or a new request
 * replacing the one it was counted on, or, where its trigger ends on {@code HOST_READ}, a read of
 * the checks that shows the host well. {@code request} holds that request's URLs, blank-separated;
 * null where none was counted on. {@code triage} is the read of this stop alone, null until made.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TaskStop(
    Trigger trigger,
    long at,
    String evidence,
    @Nullable String request,
    @Nullable StopTriage triage) {

  public TaskStop(Trigger trigger, long at, String evidence) {
    this(trigger, at, evidence, null, null);
  }

  public TaskStop withRead(StopTriage read) {
    return new TaskStop(trigger, at, evidence, request, read);
  }

  /** The stop counted on {@code requests}, when its trigger counts on a request at all. */
  public TaskStop countedOn(List<String> requests) {
    return trigger.countedOnRequest && !requests.isEmpty()
        ? new TaskStop(trigger, at, evidence, String.join(" ", requests), triage)
        : this;
  }

  /** True where the request this stop was counted on is no longer among {@code requests}. */
  public boolean voidedBy(List<String> requests) {
    return request != null && !requests.containsAll(Arrays.asList(request.split(" ")));
  }

  /**
   * True where this stop was counted on {@code requested}, or on no request, or {@code requested}
   * is blank.
   */
  public boolean countedOnOrNone(String requested) {
    return request == null
        || requested.isBlank()
        || Arrays.asList(request.split(" ")).contains(requested);
  }

  /** Names this stop alone: the same trigger set again later is another. */
  public String key() {
    return trigger + "@" + at;
  }

  public String reading() {
    String read = evidence + ". " + trigger.next;
    return trigger.kind == Trigger.Kind.BROKEN ? read : read + ", then lift or close";
  }

  /**
   * {@code reason} is the stop in five words or fewer; {@code next} is what a human reads after the
   * evidence.
   */
  @RequiredArgsConstructor
  public enum Trigger {
    STALLED(
        Kind.GUARD,
        "rounds bring nothing new",
        "Give the session what the rounds lacked; if nothing was missing, report a jagt defect",
        Ends.LIFT,
        true),
    SHIPS(
        Kind.GUARD,
        "ships with no new note",
        "Check a new note or commit waits to ship; if one does, report a jagt defect",
        Ends.LIFT,
        true),
    MISS(
        Kind.GUARD,
        "no case for this step",
        "Set off by jagt or the Master: report a jagt defect; by a session: add a case if one"
            + " should send it",
        Ends.LIFT,
        false),
    ROUNDS(
        Kind.GUARD,
        "same round sent too often",
        "Answer the session's question, or give it what it lacked",
        Ends.LIFT,
        false),
    PACE(
        Kind.GUARD,
        "too many unattended moves in an hour",
        "Read the last hour's moves: say what each one changed",
        Ends.LIFT,
        false),
    CHECKS(
        Kind.BROKEN,
        "checks cannot be read",
        "Check that the code host's MCP can list the pipelines",
        Ends.HOST_READ,
        true),
    UNDELIVERED(
        Kind.BROKEN,
        "a step never landed",
        "Check that the session's window is running",
        Ends.SESSION_ALIVE,
        false),
    UNCHANGED_FAILURE(
        Kind.GUARD,
        "same failure again",
        "Change the tree, or fix the check itself: its access, a file it needs, or a probe that"
            + " execs into a stack no earlier probe starts",
        Ends.LIFT,
        true),
    BASE_RED(
        Kind.GUARD,
        "the base is red",
        "Wait until the base compiles: the next green run of the verify command ends the stop",
        Ends.VERIFY_READ,
        true),
    INFRA(
        Kind.BROKEN,
        "checks failed on infrastructure",
        "Re-run the job or fix the runner: the next read of the checks clears it",
        Ends.HOST_READ,
        true),
    WAIT(
        Kind.BROKEN,
        "a dependency stayed down",
        "Bring up what the session named: its next report clears it",
        Ends.SESSION_REPORT,
        false),
    @JsonAlias("QA_FAILED")
    ACCEPTANCE_FAILED(
        Kind.GUARD,
        "the acceptance check failed",
        "Fix what the check needs, then lift: the same check runs once more",
        Ends.LIFT,
        false),
    ACCEPTANCE_UNREAD(
        Kind.BROKEN,
        "acceptance lacks an input",
        "Make the missing input readable: jagt's next read of it clears the stop",
        Ends.INPUT_READ,
        false),
    DEPLOY_UNREAD(
        Kind.BROKEN,
        "deploy pipeline cannot be read",
        "Check that the code host's CLI can list the deploy commit's pipelines",
        Ends.DEPLOY_READ,
        false),
    SILENT(
        Kind.GUARD,
        "session silent",
        "jagt nudged it and handed it to a fresh session; ask it where it stands",
        Ends.SESSION_REPORT,
        false),
    USAGE_LIMIT(
        Kind.GUARD,
        "usage limit reached",
        "The reset ends the stop; usageLimits.wakeOnReset in jagt.yml wakes the session then",
        Ends.SESSION_REPORT,
        false),
    FRESH_STARTS(
        Kind.GUARD,
        "too many fresh sessions",
        "The task outgrew its sessions: split it, or raise agent.freshStartCap",
        Ends.LIFT,
        false),
    PROTECTED_PATH(
        Kind.GUARD,
        "a protected path changed",
        "Read the change to it: accept it, or send the session back to undo it",
        Ends.LIFT,
        false),
    BUDGET(
        Kind.GUARD,
        "task budget spent",
        "Raise usageLimits.perTask in jagt.yml and restart jagt: a lift under the same limit"
            + " stops it again",
        Ends.LIFT,
        false),
    DESIGN(
        Kind.GUARD,
        "a design decision is open",
        "Decide the open design question, or send the session back with the answer",
        Ends.LIFT,
        false),
    NOT_REPRODUCIBLE(
        Kind.GUARD,
        "the bug does not reproduce",
        "Give the session steps that reproduce it, or close the task as not reproducible",
        Ends.LIFT,
        false),
    MISSING_CHECK(
        Kind.GUARD,
        "a required check is missing",
        "Add the check the project requires, or lift where it does not apply",
        Ends.LIFT,
        false),
    PAUSE(Kind.PAUSE, "you paused it", "Look at what you paused it for", Ends.PAUSE, false);

    private final Kind kind;
    private final String reason;
    private final String next;
    private final Ends ends;
    private final boolean countedOnRequest;

    public Kind kind() {
      return kind;
    }

    public boolean endsOn(Ends other) {
      return ends == other;
    }

    public boolean paused() {
      return ends == Ends.PAUSE;
    }

    public String reason() {
      return reason;
    }

    public String next() {
      return next;
    }

    /** Whose stop it is to read: the human's own pause, a guard jagt holds, or a failure. */
    public enum Kind {
      PAUSE,
      GUARD,
      BROKEN
    }

    /**
     * What ends a stop: a human's lift, a read of the checks that shows the outside condition gone,
     * the session's window running again, a report of the session that is no wait, a read of the
     * deploy's pipeline, a read of what an acceptance round is given, a green run of the verify
     * command, or, for a human's pause, only the human's lift.
     */
    public enum Ends {
      LIFT,
      HOST_READ,
      SESSION_ALIVE,
      SESSION_REPORT,
      DEPLOY_READ,
      INPUT_READ,
      VERIFY_READ,
      PAUSE
    }
  }
}
