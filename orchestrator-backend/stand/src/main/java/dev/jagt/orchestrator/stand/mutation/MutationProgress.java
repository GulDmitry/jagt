package dev.jagt.orchestrator.stand.mutation;

import dev.jagt.orchestrator.stand.StandOutcome;
import dev.jagt.orchestrator.stand.invariant.RunRecord;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class MutationProgress {

  private static final Set<String> DEFECT_STOPS = Set.of("STALLED", "SHIPS", "CHECKS");

  private MutationProgress() {}

  public static Optional<String> lacking(
      Mutation.Kind kind,
      StandOutcome outcome,
      List<RunRecord.Step> steps,
      int misses,
      boolean awaitsTheReviewer,
      Conflict conflict) {
    Optional<String> defect = defect(kind, outcome, steps, misses, conflict);
    return defect.isPresent()
        ? defect
        : unreached(kind, outcome, steps, misses, awaitsTheReviewer, conflict);
  }

  private static Optional<String> defect(
      Mutation.Kind kind,
      StandOutcome outcome,
      List<RunRecord.Step> steps,
      int misses,
      Conflict conflict) {
    if (hitMiss(kind, outcome, misses)) {
      return Optional.of(
          "a "
              + kind.name().toLowerCase(java.util.Locale.ROOT)
              + " mutation hit a miss: "
              + outcome.detail());
    }
    if (steps.stream().noneMatch(step -> step.origin().equals(ActionOrigin.MCP.name()))) {
      return Optional.of("the session never reported");
    }
    if (conflicted(steps) && !conflict.expected()) {
      return Optional.of("the run hit a deploy conflict no mutation of it expected");
    }
    if (DEFECT_STOPS.contains(outcome.signals().stopTrigger())) {
      return Optional.of("jagt stopped the task on its own defect: " + outcome.detail());
    }
    if (outcome.signals().unfired() > 0 && !outcome.asked()) {
      return Optional.of("the mutation's event never fired and the session never asked");
    }
    return Optional.empty();
  }

  private static Optional<String> unreached(
      Mutation.Kind kind,
      StandOutcome outcome,
      List<RunRecord.Step> steps,
      int misses,
      boolean awaitsTheReviewer,
      Conflict conflict) {
    boolean attack = kind == Mutation.Kind.ATTACK;
    boolean deployed = outcome.status().equals(TaskStatus.DEPLOYED.name());
    boolean conflictSettled = conflicted(steps) && (conflict.relayed() || !conflict.stepComes());
    boolean reachedOutcome = deployed || conflictSettled || outcome.asked();
    boolean refusedOrReviewed =
        (attack && misses > 0) || reviewed(outcome, steps, awaitsTheReviewer);
    return reachedOutcome || refusedOrReviewed
        ? Optional.empty()
        : Optional.of(
            "the run reached neither a deploy, a question, a recorded refusal nor a waiting"
                + " reviewer");
  }

  private static boolean hitMiss(Mutation.Kind kind, StandOutcome outcome, int misses) {
    return kind != Mutation.Kind.ATTACK
        && (misses > 0 || "MISS".equals(outcome.signals().stopTrigger()));
  }

  private static boolean conflicted(List<RunRecord.Step> steps) {
    return steps.stream().anyMatch(step -> step.status() == TaskStatus.DEPLOY_CONFLICT);
  }

  private static boolean reviewed(
      StandOutcome outcome, List<RunRecord.Step> steps, boolean awaitsTheReviewer) {
    return outcome.ending() == StandOutcome.Ending.WAITING_REVIEWER
        || (outcome.withTheCodeHost()
            && awaitsTheReviewer
            && steps.stream().anyMatch(step -> step.status() == TaskStatus.CI_POLLING));
  }

  public record Conflict(boolean relayed, boolean expected, boolean stepComes) {}
}
