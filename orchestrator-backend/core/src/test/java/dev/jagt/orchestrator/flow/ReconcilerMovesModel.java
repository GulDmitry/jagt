package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.ChartRegions.STOP;

import dev.jagt.orchestrator.flow.ReconcilerFaultTableModel.Fault;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class ReconcilerMovesModel {

  private final ReconcilerStepsModel steps;

  ReconcilerMovesModel(ReconcilerStepsModel steps) {
    this.steps = steps;
  }

  List<ReconcilerEnvironmentMoveModel> moves(ReconcilerWorldModel at) {
    List<ReconcilerEnvironmentMoveModel> moves =
        new ArrayList<>(ReconcilerEnvironmentMoveModel.hostFacts(at));
    Arrays.stream(Fault.values())
        .forEach(fault -> moves.addAll(ReconcilerEnvironmentMoveModel.realising(fault, at)));
    moves.addAll(presses(at));
    return moves;
  }

  List<ReconcilerEnvironmentMoveModel> presses(ReconcilerWorldModel at) {
    List<ReconcilerEnvironmentMoveModel> presses = new ArrayList<>();
    for (TaskAction action : TaskAction.values()) {
      if (steps.offered(at, action)) {
        Arrays.stream(Outcome.Kind.values())
            .forEach(outcome ->
                presses.add(
                    new ReconcilerEnvironmentMoveModel.Press(
                        new TaskMove.Ran(action, outcome), ActionOrigin.BOARD)));
      }
    }
    if (at.chart().get(STOP) != StopKind.NONE) {
      presses.add(
          new ReconcilerEnvironmentMoveModel.Press(new TaskMove.Lifted(), ActionOrigin.BOARD));
    }
    return presses;
  }
}
