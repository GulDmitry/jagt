package dev.jagt.orchestrator.task.instruction;

import dev.jagt.orchestrator.task.instruction.Instruction.Placement;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * A ledger and what a reader of the relays and rounds says is still owed: the texts of the
 * additions not yet taken, the ones the session was told to read, and the clock.
 */
record InstructionsModel(
    Instructions ledger, List<String> owedAdditions, Set<String> readAdditions, long clock) {

  static InstructionsModel empty() {
    return new InstructionsModel(Instructions.none(), List.of(), Set.of(), 0);
  }

  InstructionsModel apply(Action op) {
    return op.on(this);
  }

  InstructionsModel added(String text, Placement placement) {
    List<String> owed = new ArrayList<>(owedAdditions);
    if (placement == Placement.ADDED) {
      owed.add(text);
    }
    return new InstructionsModel(
        ledger.added(text, placement, clock + 1), owed, readAdditions, clock + 1);
  }

  InstructionsModel told() {
    return new InstructionsModel(
        ledger.told(clock + 1), owedAdditions, Set.copyOf(owedAdditions), clock + 1);
  }

  InstructionsModel taken() {
    return new InstructionsModel(
        ledger.taken(clock + 1),
        owedAdditions.stream().filter(text -> !readAdditions.contains(text)).toList(),
        Set.of(),
        clock + 1);
  }

  boolean everyOwedAdditionStands() {
    List<String> standing = ledger.standing().stream().map(Instruction::text).toList();
    return standing.containsAll(owedAdditions);
  }

  sealed interface Action {

    InstructionsModel on(InstructionsModel model);

    record Add(String text, Placement placement) implements Action {
      @Override
      public InstructionsModel on(InstructionsModel model) {
        return model.added(text, placement);
      }
    }

    record Told() implements Action {
      @Override
      public InstructionsModel on(InstructionsModel model) {
        return model.told();
      }
    }

    record Taken() implements Action {
      @Override
      public InstructionsModel on(InstructionsModel model) {
        return model.taken();
      }
    }
  }
}
