package dev.jagt.orchestrator.task.master;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * A step a human may keep for themselves even where the Master acts for them. Named rather than
 * inferred from the verbs, because one of them — answering a reviewer — is a step inside a verb
 * rather than a verb.
 */
public enum MasterRight {

  /** Opening or updating a review request. */
  SHIP,
  /** Merging into the deploy branch. */
  DEPLOY,
  /** Taking a deploy back out. */
  REVERT,
  /** Posting a drafted reply to a person on the request. */
  REPLY,
  /** Deciding what the ticket or the code leaves open, as the human would. */
  ANSWER,
  /** Deciding what the ticket leaves open while the plan gate is closed. */
  SCOPE,
  /** Telling a session its first plan holds and to start on it. */
  PLAN,
  /** Telling a session a plan after the first holds and to start on it. */
  REPLAN,
  /** Attaching the repository a session asked for to its task. */
  REPO,
  /** Lifting a stop that jagt's loop guards set. */
  LIFT,
  /**
   * Passing the code review of a round a session handed back; a plan is read whatever this says.
   */
  REVIEW,
  /** Approving a review request where the project requires an approval before the deploy. */
  APPROVE,
  /** Closing a deployed task. */
  DONE,
  /** Merging a request jagt opened for itself, outside any task. */
  MERGE,
  /** Settling an acceptance verdict the session disputes a second time. */
  ACCEPT;

  private static final String KEPT_BY_NO_ONE = "roles.master.mine keeps no ";

  /**
   * The rights a human hands over for one task: the plan gate's, which every plan decision reads.
   */
  public static List<MasterRight> handable() {
    return List.of(SCOPE, PLAN, REPLAN);
  }

  public String id() {
    return name().toLowerCase(Locale.ROOT);
  }

  /** The evidence of a stop no one holds: the key that would keep this right, and the cause. */
  public String keptByNoOne(String cause) {
    return KEPT_BY_NO_ONE + id() + ": " + cause;
  }

  /** The right a stop's evidence names as kept by no one; empty where it names none. */
  public static Optional<MasterRight> namedIn(String evidence) {
    if (!evidence.startsWith(KEPT_BY_NO_ONE)) {
      return Optional.empty();
    }
    int end = evidence.indexOf(':', KEPT_BY_NO_ONE.length());
    return of(evidence.substring(KEPT_BY_NO_ONE.length(), end < 0 ? evidence.length() : end));
  }

  public static List<String> ids() {
    return Arrays.stream(values()).map(MasterRight::id).toList();
  }

  /**
   * Empty where the word is not one of these, so a misspelled step is refused rather than ignored.
   */
  public static Optional<MasterRight> of(@Nullable String right) {
    return right == null
        ? Optional.empty()
        : Arrays.stream(values())
            .filter(value -> value.id().equals(right.strip().toLowerCase(Locale.ROOT)))
            .findFirst();
  }
}
