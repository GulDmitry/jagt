package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.RegionIds.LIFECYCLE;
import static dev.jagt.orchestrator.flow.RegionIds.STOP;

import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Turn.Holder;
import java.util.Optional;

/**
 * Reads whether a task stands where no clock, no session and no stop accounts for it. A task the
 * human, the Master or a checker holds is theirs, and a deployed task rests until the done verb; a
 * step in flight with a beat is its row's.
 */
record Stucks(Reconciler reconciler, Budgets budgets) {

  Optional<Stuck> read(Stored stored, TaskState task, long now) {
    if (closedOrStopped(stored, task) || heldByAnother(stored, task)) {
      return Optional.empty();
    }
    long standing = now - task.standing().statusSince();
    return reconciler.inFlight(stored).stream()
        .filter(step -> !stored.beats().containsKey(step))
        .filter(step -> !held(step))
        .filter(step -> standing >= budgets.deadline(step).toMillis())
        .findFirst()
        .map(Stucks::withoutBeat)
        .or(() -> noClock(stored));
  }

  private Optional<Stuck> noClock(Stored stored) {
    return reconciler.inFlight(stored).isEmpty()
        ? Optional.of(new Stuck(Stuck.Reason.NO_CEILING, Stuck.NO_CEILING_NAME))
        : Optional.empty();
  }

  private static Stuck withoutBeat(ProgressStep step) {
    return new Stuck(
        step instanceof ProgressStep.SessionTurn ? Stuck.Reason.NO_SESSION : Stuck.Reason.NO_EXIT,
        step.id());
  }

  private boolean held(ProgressStep step) {
    return budgets.reachLost()
        && (step instanceof ProgressStep.InfraRerun || step instanceof ProgressStep.Deploy);
  }

  private static boolean closedOrStopped(Stored stored, TaskState task) {
    return stored.chart().get(LIFECYCLE) == TaskStatus.DONE
        || stored.chart().get(STOP) != StopKind.NONE
        || stored.pendingStop() != null
        || task.standing().claim() != null;
  }

  private boolean heldByAnother(Stored stored, TaskState task) {
    return Boolean.TRUE.equals(task.work().session().alive())
        || ownsTurn(reconciler.holder(stored));
  }

  private static boolean ownsTurn(Holder holder) {
    return switch (holder) {
      case null -> throw new IllegalArgumentException("holder");
      case Holder.Fixed fixed ->
          fixed == Holder.Fixed.HUMAN
              || fixed == Holder.Fixed.ARBITER
              || fixed == Holder.Fixed.NOBODY;
      case Holder.Role role -> true;
    };
  }
}
