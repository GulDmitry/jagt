package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.instruction.Delivery;
import dev.jagt.orchestrator.task.instruction.Instruction;
import dev.jagt.orchestrator.task.instruction.Instruction.Placement;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class InstructionMovesTest {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  private static final InstructionMoves MOVES = REDUCER.books().instructions();

  private final TaskState fresh = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();

  @Test
  @Tag("scenario:instruction-ledger/an-addition-stands-under-the-brief")
  void writesAnAddedInstructionWithItsPlacementAndTime() {
    TaskState added = MOVES.added(fresh, "keep both imports", Placement.ADDED, 1_000);

    assertThat(added.instructions().entries())
        .containsExactly(
            new Instruction(1, "keep both imports", Placement.ADDED, new Delivery.Written(1_000)));
  }

  @Test
  @Tag("scenario:instruction-ledger/a-session-takes-what-it-was-told-to-read")
  void marksWrittenInstructionsReadWhenTheSessionIsTold() {
    TaskState added = MOVES.added(fresh, "brief", Placement.STANDING, 1_000);

    TaskState told = MOVES.read(added, 2_000);

    assertThat(told.instructions().entries())
        .extracting(Instruction::delivery)
        .containsExactly(new Delivery.Read(2_000));
  }

  @Test
  @Tag("scenario:instruction-ledger/an-addition-made-meanwhile-stays-owed")
  void marksReadInstructionsTakenAndLeavesWrittenAloneWhenTheTurnCloses() {
    TaskState read = MOVES.read(MOVES.added(fresh, "brief", Placement.STANDING, 1_000), 2_000);
    TaskState pending = MOVES.added(read, "late addition", Placement.ADDED, 3_000);

    TaskState closed = REDUCER.turns().turnClosed(pending, 4_000);

    assertThat(closed.instructions().entries())
        .extracting(Instruction::delivery)
        .containsExactly(new Delivery.Taken(4_000), new Delivery.Written(3_000));
  }
}
