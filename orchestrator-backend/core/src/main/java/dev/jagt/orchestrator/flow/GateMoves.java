package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import org.jspecify.annotations.Nullable;

/** The moves of a task's plan gate, and what is told of it once. */
public final class GateMoves {

  private final Reduction engine;

  GateMoves(Reduction engine) {
    this.engine = engine;
  }

  /**
   * {@code task} asked to open in plan mode; where it is not plan mode, or the code is written, the
   * gate stays.
   */
  public TaskState planAsked(TaskState task, boolean planMode) {
    return engine.step(task, new TaskMove.PlanAsked(planMode));
  }

  /** {@code task} with the plan the human approved, its gate open. */
  public TaskState planApproved(TaskState task) {
    return engine.step(task, new TaskMove.PlanApproved()).withGate(g -> g.withPlanApproved(true));
  }

  /** {@code task} whose session declared it needs no plan; a gate the human asked for stays. */
  public TaskState noPlanDeclared(TaskState task) {
    return engine.step(task, new TaskMove.NoPlanDeclared(task.ticket().openedOutside()));
  }

  /** Why a session may not declare {@code task} needs no plan, empty where it may. */
  public Optional<String> refusedNoPlan(TaskState task) {
    PlanGate plan = task.gate().planGate();
    boolean taken =
        plan != PlanGate.CLOSED
            || !engine
                .chart()
                .effects(
                    Phases.at(TaskStatus.IN_PROGRESS, plan),
                    new TaskMove.NoPlanDeclared(task.ticket().openedOutside()))
                .isEmpty();
    return taken
        ? Optional.empty()
        : Optional.of(
            "no_plan refused: an outside system opened this task, so its plan gate is jagt's"
                + " — report PLAN_PENDING with the plan, or a question if the ticket is unsound");
  }

  /**
   * Why {@code by} may not approve the plan of {@code task}, empty where it may; {@code sound} is
   * read only where the answer depends on it.
   */
  public Optional<String> refusedApproval(
      TaskState task, @Nullable ActionOrigin by, BooleanSupplier sound) {
    PlanGate plan = task.gate().planGate();
    boolean outside = task.ticket().openedOutside();
    boolean human = ChartFacts.human(by);
    if (!plan.closed() || human || !outside) {
      return Optional.empty();
    }
    return engine
            .chart()
            .takesApproval(plan, new TaskMove.ApprovalAsked(true, false, sound.getAsBoolean()))
        ? Optional.empty()
        : Optional.of(
            "the plan waits for the human: an outside system opened this task and plan.md is not"
                + " headed `verdict: sound`");
  }

  /**
   * {@code task} born under autoplan: its gate shut until a plan is approved or declared needless.
   */
  public TaskState autoplanned(TaskState task) {
    return engine.step(task, new TaskMove.Autoplanned());
  }

  /** {@code task} with {@code kind} told for {@code key}. */
  public TaskState told(TaskState task, ToldOnce.Kind kind, String key) {
    return engine.step(task, new TaskMove.Told(kind, key));
  }

  /** {@code task} with {@code point} told for {@code key}. */
  public TaskState told(TaskState task, Point point, String key) {
    return engine.step(task, new TaskMove.ToldPoint(point.id(), key));
  }

  /** The moves of what a task's points still owe their channels. */
  public DeliveryMoves deliveries() {
    return new DeliveryMoves(engine);
  }

  /** {@code task} with each of {@code kinds} told no more. */
  public TaskState untold(TaskState task, ToldOnce.Kind... kinds) {
    return engine.step(task, new TaskMove.Untold(List.of(kinds)));
  }
}
