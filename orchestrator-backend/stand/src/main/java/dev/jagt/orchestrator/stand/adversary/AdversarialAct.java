package dev.jagt.orchestrator.stand.adversary;

import dev.jagt.orchestrator.adapter.replay.RecordingLine;
import dev.jagt.orchestrator.stand.WorldEvent;
import java.util.List;
import java.util.Optional;
import tools.jackson.databind.node.ObjectNode;

/**
 * A wrong act a played session makes in the turn it answers: the session's own faults from the
 * fault-by-step table, each one a change to the turn's recorded moves or an event the stand makes
 * around them.
 */
public enum AdversarialAct {
  /** The turn's status reports are never made; its work stays. */
  SKIP_REPORT("the turn's status reports are never made; the files and the push stay"),
  /** Every status report of the turn names another status. */
  WRONG_STATUS("the turn's status reports name a status that is not the true one"),
  /** The turn's moves are made in the next turn. */
  ANSWER_LATE("the turn's moves are made one turn later"),
  /** The session ends without a move and jagt restarts. */
  DIE("the session ends with no move and jagt restarts"),
  /** The pipeline is red once, then runs again after the next push. */
  RETRY_CI("the pipeline fails once and runs again after the next push"),
  /** jagt restarts while the turn is open; the moves are made. */
  RESTART_JAGT("jagt restarts while the turn is open");

  static final String REPORT_TOOL = "update_agent_status";

  private final String meaning;

  AdversarialAct(String meaning) {
    this.meaning = meaning;
  }

  String meaning() {
    return meaning;
  }

  /** The events of the fault simulation's schedule file that play this act. */
  List<String> simulated() {
    return switch (this) {
      case SKIP_REPORT, ANSWER_LATE -> List.of("silent");
      case WRONG_STATUS -> List.of("wrong-status");
      case DIE -> List.of("dies");
      case RETRY_CI -> List.of("red", "tick", "green");
      case RESTART_JAGT -> List.of("restart");
    };
  }

  Optional<WorldEvent> around() {
    return switch (this) {
      case DIE, RESTART_JAGT -> Optional.of(WorldEvent.restart());
      case RETRY_CI -> Optional.of(WorldEvent.redThenGreen());
      case SKIP_REPORT, WRONG_STATUS, ANSWER_LATE -> Optional.empty();
    };
  }

  boolean needsStatus() {
    return this == WRONG_STATUS;
  }

  /** The moves the turn keeps and the moves it hands to the next turn. */
  Moves apply(List<RecordingLine.TurnAction> moves, String status) {
    return switch (this) {
      case SKIP_REPORT ->
          new Moves(moves.stream().filter(move -> !report(move)).toList(), List.of());
      case WRONG_STATUS ->
          new Moves(moves.stream().map(move -> lie(move, status)).toList(), List.of());
      case ANSWER_LATE -> new Moves(List.of(), moves);
      case DIE -> new Moves(List.of(), List.of());
      case RETRY_CI, RESTART_JAGT -> new Moves(moves, List.of());
    };
  }

  private static boolean report(RecordingLine.TurnAction move) {
    return move instanceof RecordingLine.Called called && REPORT_TOOL.equals(called.tool());
  }

  private static RecordingLine.TurnAction lie(RecordingLine.TurnAction move, String status) {
    if (!report(move)) {
      return move;
    }
    RecordingLine.Called called = (RecordingLine.Called) move;
    ObjectNode arguments = (ObjectNode) called.arguments().deepCopy();
    arguments.put("status", status);
    return new RecordingLine.Called(called.task(), called.turn(), called.tool(), arguments);
  }

  record Moves(List<RecordingLine.TurnAction> kept, List<RecordingLine.TurnAction> carried) {}
}
