package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.StandInStatuses;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.master.MasterRight;
import dev.jagt.orchestrator.task.turn.AgentReport;

/**
 * The one table of what the Master does about a verdict standing on a task: a pure function of what
 * it heard, the stage, the rights it holds and what earlier ticks left.
 */
public final class MasterReaction {

  /** Why the Master stops answering a question no answer of its own has moved on. */
  public static final String RUNAWAY = "answers over a tree nothing changed in";

  private MasterReaction() {}

  public static Reaction react(Heard heard, Stage stage, Holder holder, Standing standing) {
    return switch (heard) {
      case READY -> ready(stage, holder, standing);
      case NOT_READY -> standing.settled() ? new Reaction.Wait() : new Reaction.Return(stage);
      case QUESTION -> standing.settled() ? new Reaction.Wait() : new Reaction.Ask(false);
      case UNREAD -> leave(standing, Cause.UNREAD_ROUND);
      case NOTHING -> nothing(stage, holder, standing);
      case ASKED -> asked(stage, holder, standing);
    };
  }

  /**
   * The reaction to a verdict of {@code kind} on {@code task}, whose round is or is not settled.
   */
  public static Reaction react(
      TaskState task, ReviewKind kind, ConfigFile.ArbiterConfig config, boolean settled) {
    return react(
        Heard.of(kind), Stage.of(task), Holder.of(task, config), Standing.of(task, settled));
  }

  /** Whether the Master reads this task's rounds now. */
  public static boolean reads(TaskState task) {
    return StandInStatuses.readByTheArbiter(task.standing().status()) && !task.work().stopped();
  }

  /** Whether the human gave the Master the answer right. */
  public static boolean answers(ConfigFile.ArbiterConfig config) {
    return config.may(MasterRight.ANSWER);
  }

  /** A ready ship held on drafts no human keeps waits on no one, so the task stops. */
  public static Reaction notShipped(ShipResult result, ConfigFile.ArbiterConfig config) {
    return result == ShipResult.DRAFTS_HELD && config.may(MasterRight.REPLY)
        ? new Reaction.StopUnowned(MasterRight.REPLY, result.cause())
        : new Reaction.Wait();
  }

  /** A ship is tried again on the same verdict until it ships: what makes it due changes. */
  private static Reaction ready(Stage stage, Holder holder, Standing standing) {
    return switch (stage) {
      case PLAN -> readyPlan(holder, standing);
      case ROUND ->
          holder.ships()
              ? new Reaction.Press(Reaction.Verb.SHIP)
              : leave(standing, Cause.SHIP_KEPT);
    };
  }

  private static Reaction readyPlan(Holder holder, Standing standing) {
    if (standing.settled()) {
      return new Reaction.Wait();
    }
    return holder.approvesPlan() && !holder.keepsPlanGate()
        ? new Reaction.Press(Reaction.Verb.APPROVE_PLAN)
        : leave(standing, Cause.PLAN_KEPT);
  }

  private static Reaction leave(Standing standing, Cause cause) {
    return standing.settled()
        ? new Reaction.Wait()
        : new Reaction.LeaveToHuman(cause, cause.text());
  }

  /**
   * No verdict stands: the round is asked for, unless it is settled, unreadable or being answered.
   */
  private static Reaction nothing(Stage stage, Holder holder, Standing standing) {
    boolean answerJobOwns = standing.asking() && stage == Stage.ROUND && holder.answers();
    return standing.settled() || !standing.readable() || answerJobOwns
        ? new Reaction.Wait()
        : new Reaction.Ask(false);
  }

  private static Reaction asked(Stage stage, Holder holder, Standing standing) {
    if (!standing.readable() || !holder.answers() || standing.settled()) {
      return new Reaction.Wait();
    }
    if (standing.withheld().owned()) {
      return new Reaction.LeaveToHuman(Cause.WITHHELD, standing.withheld().cause());
    }
    if (standing.withheld() != Withheld.NONE) {
      return new Reaction.StopUnowned(MasterRight.ANSWER, standing.withheld().cause());
    }
    if (stage == Stage.PLAN) {
      return new Reaction.Wait();
    }
    if (standing.answersOverTree() >= MasterDecisions.RUNAWAY) {
      return new Reaction.StopUnowned(MasterRight.ANSWER, RUNAWAY);
    }
    return new Reaction.Ask(standing.answersOverTree() >= MasterDecisions.ANSWERS_PER_TREE);
  }

  /** What the Master heard: a verdict, nothing yet, or a session that stopped to ask. */
  public enum Heard {
    READY,
    NOT_READY,
    QUESTION,
    UNREAD,
    NOTHING,
    ASKED;

    public static Heard of(ReviewKind kind) {
      return switch (kind) {
        case READY -> READY;
        case NOT_READY -> NOT_READY;
        case QUESTION -> QUESTION;
        case UNREAD -> UNREAD;
      };
    }
  }

  public enum Stage {
    PLAN,
    ROUND;

    public static Stage of(TaskState task) {
      return StageStatuses.holdsPlan(task.standing().status()) ? PLAN : ROUND;
    }
  }

  /** The rights the human gave the Master and the plan gate the human keeps. */
  public record Holder(
      boolean ships, boolean approvesPlan, boolean keepsPlanGate, boolean answers) {

    public static Holder of(TaskState task, ConfigFile.ArbiterConfig config) {
      return new Holder(
          config.may(MasterRight.SHIP),
          config.mayApprovePlan(task),
          task.gate().planGate().keptForTheHuman(),
          config.may(MasterRight.ANSWER));
    }
  }

  /** What no prose answer settles. */
  public enum Withheld {
    NONE(""),
    PERMISSION("a permission only the human grants"),
    NO_TEXT("a question with no text"),
    REPOSITORY("a repository jagt attaches"),
    PLAN_GATE("a question the human keeps while the plan gate is closed");

    private final String cause;

    Withheld(String cause) {
      this.cause = cause;
    }

    public String cause() {
      return cause;
    }

    /**
     * A question someone holds: a repository the repo right attaches, a plan-gate question the
     * scope right keeps.
     */
    public boolean owned() {
      return this == REPOSITORY || this == PLAN_GATE;
    }

    public static Withheld of(TaskState task, ConfigFile.ArbiterConfig config) {
      if (task.standing().report() == AgentReport.PERMISSION) {
        return PERMISSION;
      }
      if (task.standing().message() == null) {
        return NO_TEXT;
      }
      if (task.work().asksForRepository()) {
        return REPOSITORY;
      }
      if (task.gate().planGate().closed() && !config.mayAnswerBeforeThePlan(task)) {
        return PLAN_GATE;
      }
      return NONE;
    }
  }

  /**
   * What earlier ticks left. {@code settled}: this round already has its reaction, or its question
   * was asked. {@code readable}: the Master reads the task now. {@code asking}: a session question
   * stands that the Master answers on a round.
   */
  public record Standing(
      boolean settled, boolean readable, boolean asking, Withheld withheld, int answersOverTree) {

    public static Standing of(TaskState task, boolean settled) {
      return new Standing(settled, reads(task), false, Withheld.NONE, 0);
    }
  }

  /** Why the Master leaves a verdict to the human. */
  public enum Cause {
    UNREAD_ROUND("jagt could not read the round"),
    SHIP_KEPT("shipping is the human's"),
    PLAN_KEPT("the plan's approval is the human's"),
    WITHHELD("a question no answer settles");

    private final String text;

    Cause(String text) {
      this.text = text;
    }

    public String text() {
      return text;
    }
  }

  public sealed interface Reaction {

    enum Verb {
      SHIP,
      APPROVE_PLAN
    }

    /** The Master presses a verb of the human's. */
    record Press(Verb verb) implements Reaction {}

    /** The round or plan goes back to the session that wrote it. */
    record Return(Stage stage) implements Reaction {}

    /** Nothing moves: the verdict is recorded and the move is the human's. */
    record LeaveToHuman(Cause cause, String reason) implements Reaction {}

    /** Nothing moves and the task stops: the human keeps no {@code right} to take the step. */
    record StopUnowned(MasterRight right, String reason) implements Reaction {}

    /** A question goes to its answerer; {@code stuck} tells it the approach must change. */
    record Ask(boolean stuck) implements Reaction {}

    /** This verdict already has its reaction, or nothing is due. */
    record Wait() implements Reaction {}
  }
}
