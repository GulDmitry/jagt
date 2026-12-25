package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.instruction.Instruction;

/** The moves of the instructions a task's session owes: given, then told to read. */
public final class InstructionMoves {

  private final Reduction engine;

  InstructionMoves(Reduction engine) {
    this.engine = engine;
  }

  public TaskState added(TaskState task, String text, Instruction.Placement placement, long at) {
    return engine.step(task, new Bookkeeping.InstructionAdded(text, placement, at));
  }

  public TaskState read(TaskState task, long at) {
    return engine.step(task, new Bookkeeping.InstructionsRead(at));
  }
}
