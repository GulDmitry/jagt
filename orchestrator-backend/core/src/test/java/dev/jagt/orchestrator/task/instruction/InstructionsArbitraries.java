package dev.jagt.orchestrator.task.instruction;

import dev.jagt.orchestrator.task.instruction.Instruction.Placement;
import java.util.List;
import java.util.stream.IntStream;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;

final class InstructionsArbitraries {

  private enum Kind {
    ADD_STANDING,
    ADD_ADDED,
    TOLD,
    TAKEN
  }

  private InstructionsArbitraries() {}

  /** Relays and rounds in any order; every addition has a text of its own. */
  static Arbitrary<List<InstructionsModel.Action>> interleavings() {
    return Arbitraries.of(Kind.class)
        .list()
        .ofMaxSize(40)
        .map(kinds ->
            IntStream.range(0, kinds.size()).mapToObj(at -> op(kinds.get(at), at)).toList());
  }

  private static InstructionsModel.Action op(Kind kind, int at) {
    return switch (kind) {
      case ADD_STANDING -> new InstructionsModel.Action.Add("standing " + at, Placement.STANDING);
      case ADD_ADDED -> new InstructionsModel.Action.Add("added " + at, Placement.ADDED);
      case TOLD -> new InstructionsModel.Action.Told();
      case TAKEN -> new InstructionsModel.Action.Taken();
    };
  }
}
