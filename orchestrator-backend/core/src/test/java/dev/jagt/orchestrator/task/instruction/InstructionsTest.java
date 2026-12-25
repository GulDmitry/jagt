package dev.jagt.orchestrator.task.instruction;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.instruction.Instruction.Placement;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class InstructionsTest {

  @Test
  void keepsAnAdditionTheSessionStillOwesWhenAnotherIsAdded() {
    Instructions ledger =
        Instructions.none()
            .added("brief", Placement.STANDING, 1)
            .added("keep both imports", Placement.ADDED, 2)
            .added("drop the old import", Placement.ADDED, 3);

    assertThat(ledger.standing())
        .extracting(Instruction::text)
        .containsExactly("brief", "keep both imports", "drop the old import");
  }

  @Test
  @Tag("scenario:instruction-ledger/a-standing-instruction-keeps-what-is-still-owed")
  void keepsAnAdditionTheSessionStillOwesWhenStandingInstructionIsGiven() {
    Instructions ledger =
        Instructions.none()
            .added("brief", Placement.STANDING, 1)
            .added("keep both imports", Placement.ADDED, 2)
            .added("new brief", Placement.STANDING, 3);

    assertThat(ledger.standing())
        .extracting(Instruction::text)
        .containsExactly("keep both imports", "new brief");
  }

  @Test
  void replacesAnAdditionOnceTheSessionTookIt() {
    Instructions ledger =
        Instructions.none()
            .added("brief", Placement.STANDING, 1)
            .added("keep both imports", Placement.ADDED, 2)
            .told(3)
            .taken(4)
            .added("drop the old import", Placement.ADDED, 5);

    assertThat(ledger.standing())
        .extracting(Instruction::text)
        .containsExactly("brief", "drop the old import");
  }

  @Test
  void replacesTheStandingInstructionAndEveryAdditionTaken() {
    Instructions ledger =
        Instructions.none()
            .added("brief", Placement.STANDING, 1)
            .added("keep both imports", Placement.ADDED, 2)
            .told(3)
            .taken(4)
            .added("new brief", Placement.STANDING, 5);

    assertThat(ledger.standing()).extracting(Instruction::text).containsExactly("new brief");
  }

  @Test
  void keepsNoTextOfAnInstructionItReplaced() {
    Instructions ledger =
        Instructions.none()
            .added("old brief", Placement.STANDING, 1)
            .added("new brief", Placement.STANDING, 2);

    assertThat(ledger.entries().getFirst().text()).isEmpty();
  }

  @Test
  void namesOnlyTheFirstInstructionThatReplacedAnInstructionInTheTrace() {
    Instructions ledger =
        Instructions.none()
            .added("old brief", Placement.STANDING, 1)
            .added("new brief", Placement.STANDING, 20)
            .added("newest brief", Placement.STANDING, 30);

    assertThat(ledger.entries().getFirst().delivery()).isEqualTo(new Delivery.Superseded(20, 2));
  }

  @Test
  void keepsTheStandingInstructionWhenAnAdditionIsAddedToIt() {
    Instructions ledger =
        Instructions.none()
            .added("brief", Placement.STANDING, 1)
            .told(2)
            .taken(3)
            .added("keep both imports", Placement.ADDED, 4);

    assertThat(ledger.entries().getFirst().delivery()).isEqualTo(new Delivery.Taken(3));
  }

  @Test
  void replacesAnAdditionTheSessionTookWhenStandingInstructionIsGiven() {
    Instructions ledger =
        Instructions.none()
            .added("keep both imports", Placement.ADDED, 1)
            .told(2)
            .taken(3)
            .added("brief", Placement.STANDING, 4);

    assertThat(ledger.entries().getFirst().delivery()).isEqualTo(new Delivery.Superseded(4, 2));
  }

  @Test
  void keepsAtMostTwentyReplacedInstructionsAsTrace() {
    Instructions ledger =
        IntStream.rangeClosed(1, 30)
            .boxed()
            .reduce(
                Instructions.none(),
                (held, at) -> held.added("brief " + at, Placement.STANDING, at),
                (_, later) -> later);

    assertThat(ledger.entries()).hasSize(21);
  }
}
