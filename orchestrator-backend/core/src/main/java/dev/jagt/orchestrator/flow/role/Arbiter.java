package dev.jagt.orchestrator.flow.role;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.StandInStatuses;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.master.MasterRight;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** The one role that stands where the human stands: its id and what it may press. */
public final class Arbiter {

  public static final String ID = "master";

  /** A verb the word of a {@link MasterRight} keeps as well. */
  private static final Map<TaskAction, MasterRight> STEPS =
      Map.of(TaskAction.ADD_REPO, MasterRight.REPO);

  /** The moves an answer to a session's question may be, each under the step that grants it. */
  private static final Map<TaskAction, MasterRight> ANSWERS =
      Map.of(TaskAction.SHIP, MasterRight.SHIP, TaskAction.DEPLOY, MasterRight.DEPLOY);

  private Arbiter() {}

  /** {@code mine} are the words the human keeps even where the Master acts: steps and verb ids. */
  public record Profile(MasterMode mode, Set<String> mine) {

    public static final Profile OFF = new Profile(MasterMode.OFF, Set.of());

    public Profile {
      mine = Set.copyOf(mine);
    }

    public boolean running() {
      return mode != MasterMode.OFF;
    }

    /** Whether the Master reads the plan or round standing at {@code status}, not you. */
    public boolean reads(TaskStatus status) {
      return running() && StandInStatuses.readByTheArbiter(status) && !keepsTheRound(status);
    }

    /** Whether the Master reads what stands at {@code status}, once verification has passed. */
    public boolean headedFor(TaskStatus status) {
      return running() && StandInStatuses.headedForTheArbiter(status) && !keepsTheRound(status);
    }

    private boolean keepsTheRound(TaskStatus status) {
      return status != TaskStatus.PLAN_PENDING && keeps(MasterRight.REVIEW.id());
    }

    public boolean may(MasterRight right) {
      return mode == MasterMode.ACT && !mine.contains(right.id());
    }

    /**
     * Whether the Master may act under {@code right} on {@code task}, its handed rights included.
     */
    public boolean may(MasterRight right, TaskState task) {
      return mode == MasterMode.ACT && !keepsOn(right.id(), task);
    }

    /**
     * The ids of the handable rights the human keeps on {@code task}; none unless the Master acts.
     */
    public List<String> keptOn(TaskState task) {
      return mode == MasterMode.ACT
          ? MasterRight.handable().stream()
              .map(MasterRight::id)
              .filter(id -> keepsOn(id, task))
              .toList()
          : List.of();
    }

    public boolean keeps(String verb) {
      return mine.contains(verb.strip().toLowerCase(Locale.ROOT));
    }

    public boolean keeps(TaskAction action, TaskState task) {
      return keepsOn(action.id(), task)
          || step(action, task).map(right -> keepsOn(right.id(), task)).orElse(false);
    }

    private boolean keepsOn(String word, TaskState task) {
      return mine.contains(word) && !task.work().arbiterOrNone().handed().contains(word);
    }

    /** The move {@code id} names where the Master holds it, else none. */
    public Optional<TaskAction> holds(String id, TaskState task) {
      return TaskAction.byId(id.strip().toLowerCase(Locale.ROOT))
          .filter(action -> Optional.ofNullable(ANSWERS.get(action)).filter(this::may).isPresent())
          .filter(action -> !keeps(action, task));
    }

    /** Whether the Master may approve the plan that waits on {@code task}. */
    public boolean mayApprovePlan(TaskState task) {
      return may(planRight(task), task);
    }

    /**
     * Whether the Master may answer the question that waits on {@code task} while its plan gate is
     * closed: at {@code PLAN_PENDING} it asks for the plan's approval, anywhere else it asks what
     * the ticket leaves open.
     */
    public boolean mayAnswerBeforeThePlan(TaskState task) {
      return may(
          StageStatuses.holdsPlan(task.standing().status()) ? planRight(task) : MasterRight.SCOPE,
          task);
    }

    private static Optional<MasterRight> step(TaskAction action, TaskState task) {
      return action == TaskAction.APPROVE_PLAN
          ? Optional.of(planRight(task))
          : Optional.ofNullable(STEPS.get(action));
    }

    private static MasterRight planRight(TaskState task) {
      return RoundLead.planRight(task);
    }

    /**
     * This profile where the Master stands in, none where it read the round or left the task to the
     * human; what it keeps stays kept.
     */
    public Profile at(MasterPhase phase) {
      return phase == MasterPhase.STANDS_IN ? this : new Profile(MasterMode.OFF, mine);
    }

    public Profile at(TaskState task) {
      return at(MasterPhase.of(task), RoundLead.of(task));
    }

    /** A round read keeps the Master's rights where it holds the move that round leads to. */
    public Profile at(MasterPhase phase, RoundLead lead) {
      return phase == MasterPhase.READ && mode == MasterMode.ACT && !lead.keeps(mine)
          ? this
          : at(phase);
    }

    /** The Master runs and has read the plan or round in front. */
    public boolean reading(TaskState task) {
      return running() && MasterPhase.readTheRoundInFront(task);
    }
  }
}
