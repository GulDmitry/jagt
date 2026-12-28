package dev.jagt.orchestrator.config.review;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.master.MasterRight;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import lombok.With;
import org.jspecify.annotations.Nullable;

/**
 * The Master session: judging unless a human turned it off or up to act. {@code brief} is the file
 * saying what it judges — the thing that outlives every session it runs.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@With
public record ArbiterConfig(
    @Nullable String mode,
    @Nullable String brief,
    @Nullable String model,
    @Nullable List<String> mine,
    @Nullable List<String> withhold) {

  /** Copied from `roles/master/brief.md.dist`, and not versioned. */
  private static final String BRIEF = "roles/master/brief.md";

  public static ArbiterConfig defaults() {
    return new ArbiterConfig(null, null, null, null, null);
  }

  /**
   * Steps and verbs a human keeps for themselves, by name; anything not named here the Master holds
   * in `act`. Unset keeps every step, since the start refuses it and a hand-off nobody named must
   * not reach the Master.
   */
  public List<String> kept() {
    return mine == null ? MasterRight.ids() : mine;
  }

  /**
   * The name this list had before it was written from the human's side; refused rather than
   * ignored.
   */
  public boolean usesTheRetiredName() {
    return withhold != null;
  }

  /**
   * The evidence of a stop on a question the Master holds but did not settle; none where the human
   * keeps the answer or the Master does not act.
   */
  public Optional<String> answerHeldByNoOne(String cause) {
    return may(MasterRight.ANSWER)
        ? Optional.of(MasterRight.ANSWER.keptByNoOne(cause))
        : Optional.empty();
  }

  /** Whether the session may do this, which in any mode but `act` is never. */
  public boolean may(MasterRight right) {
    return profile().may(right);
  }

  /** Whether the Master may post a reply to a person, which `mine` keeps by naming `reply`. */
  public boolean mayReply() {
    return may(MasterRight.REPLY);
  }

  /** Whether the Master may approve the plan that waits on this task, first or later. */
  public boolean mayApprovePlan(TaskState task) {
    return profile().mayApprovePlan(task);
  }

  /** Whether the Master may answer the question waiting on this task, its plan gate closed. */
  public boolean mayAnswerBeforeThePlan(TaskState task) {
    return profile().mayAnswerBeforeThePlan(task);
  }

  /** The file it judges by. Named here so an install that copied the shipped one sets nothing. */
  public String briefOrDefault() {
    return brief == null || brief.isBlank() ? BRIEF : brief;
  }

  /**
   * Blank inherits whatever the agent CLI would have used; reading is the half worth paying for.
   */
  public String modelOrInherited() {
    return model == null || model.isBlank() ? "" : model.strip();
  }

  /** OFF where unset or not a word this machine has: an unreadable setting starts nothing. */
  public MasterMode modeOrDefault() {
    return MasterMode.of(mode).orElse(MasterMode.OFF);
  }

  public boolean running() {
    return modeOrDefault() != MasterMode.OFF;
  }

  public boolean acts() {
    return modeOrDefault() == MasterMode.ACT;
  }

  public Arbiter.Profile profile() {
    return new Arbiter.Profile(
        modeOrDefault(),
        kept().stream()
            .map(word -> word.strip().toLowerCase(Locale.ROOT))
            .collect(java.util.stream.Collectors.toSet()));
  }
}
