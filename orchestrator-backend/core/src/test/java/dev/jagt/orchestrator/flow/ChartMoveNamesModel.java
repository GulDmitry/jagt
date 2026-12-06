package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.repo.RequestPhase;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Arrays;
import java.util.Map;

final class ChartMoveNamesModel {

  private static final Map<String, TaskMove> LITERAL_MOVES =
      Map.of(
          "verified",
          new TaskMove.Verified(true),
          "verification failed",
          new TaskMove.Verified(false),
          "conflicted repository left",
          new TaskMove.RepoLeft("api", RequestPhase.NONE, TaskMove.ConflictDrop.LANDS),
          "conflicted repository left, nothing landed",
          new TaskMove.RepoLeft("api", RequestPhase.NONE, TaskMove.ConflictDrop.RETURNS),
          "acceptance round declined",
          new TaskMove.Checked.RoundDeclined(
              "acceptance", AgentReport.NO_CHANGES, TaskStatus.IN_PROGRESS),
          ChartEdgeModel.ALWAYS,
          new TaskMove.Ticked(true, false, true, false, false, false));

  private ChartMoveNamesModel() {}

  static TaskMove moveFor(ChartEdgeModel edge) {
    if (!ChartEdgeModel.ALWAYS.equals(edge.label())) {
      return moveNamed(edge.label());
    }
    return switch (edge.to()) {
      case CI_FAILED -> new TaskMove.Ticked(false, true, true, false, false, false);
      case DEPLOY_CONFLICT -> new TaskMove.Ticked(false, false, false, true, false, false);
      case DEPLOYED -> new TaskMove.Ticked(false, false, false, false, false, true);
      default -> moveNamed(edge.label());
    };
  }

  static TaskMove moveNamed(String label) {
    TaskMove literal = LITERAL_MOVES.get(label);
    if (literal != null) {
      return literal;
    }
    if (label.startsWith("offers ")) {
      return new TaskMove.Offers(actionNamed(label.substring("offers ".length())));
    }
    if (label.startsWith("report ")) {
      String reported = label.substring("report ".length());
      boolean owed = reported.endsWith(" owing verification");
      return new TaskMove.Reported(
          TaskStatus.valueOf(reported.replace(" owing verification", "")), owed);
    }
    int space = label.indexOf(' ');
    return new TaskMove.Ran(
        actionNamed(label.substring(0, space)), Outcome.Kind.valueOf(label.substring(space + 1)));
  }

  private static TaskAction actionNamed(String id) {
    return Arrays.stream(TaskAction.values())
        .filter(action -> action.id().equals(id))
        .findFirst()
        .orElseThrow();
  }
}
