package dev.jagt.orchestrator.task.instruction;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.instruction.Instruction.Placement;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class InstructionsDeliveryTest {

  @Test
  @Tag("scenario:instruction-ledger/a-session-takes-what-it-was-told-to-read")
  void movesWhatWasWrittenToReadWhenTheSessionIsTold() {
    Instructions ledger = Instructions.none().added("brief", Placement.STANDING, 1).told(2);

    assertThat(ledger.entries().getFirst().delivery()).isEqualTo(new Delivery.Read(2));
  }

  @Test
  @Tag("scenario:instruction-ledger/an-addition-made-meanwhile-stays-owed")
  void movesOnlyWhatWasReadToTakenWhenTheSessionReports() {
    Instructions ledger =
        Instructions.none()
            .added("brief", Placement.STANDING, 1)
            .told(2)
            .added("late addition", Placement.ADDED, 3)
            .taken(4);

    assertThat(ledger.entries())
        .extracting(Instruction::delivery)
        .containsExactly(new Delivery.Taken(4), new Delivery.Written(3));
  }

  @Test
  void countsAnInstructionUnreadUntilTheSessionIsTold() {
    Instructions written = Instructions.none().added("brief", Placement.STANDING, 1);

    assertThat(written.unread()).isTrue();
    assertThat(written.told(2).unread()).isFalse();
  }

  @Test
  void countsAnInstructionOwedUntilTheSessionReports() {
    Instructions read = Instructions.none().added("brief", Placement.STANDING, 1).told(2);

    assertThat(read.owed()).isTrue();
    assertThat(read.taken(3).owed()).isFalse();
  }

  @ParameterizedTest
  @MethodSource("exits")
  void namesEveryStateAnInstructionCanPassToFromEachDelivery(
      Delivery state, List<Class<? extends Delivery>> expected) {
    assertThat(state.exits()).containsExactlyInAnyOrderElementsOf(expected);
  }

  static Stream<Arguments> exits() {
    return Stream.of(
        Arguments.of(
            new Delivery.Written(1), List.of(Delivery.Read.class, Delivery.Superseded.class)),
        Arguments.of(
            new Delivery.Read(1), List.of(Delivery.Taken.class, Delivery.Superseded.class)),
        Arguments.of(new Delivery.Taken(1), List.of()),
        Arguments.of(new Delivery.Superseded(1, 2), List.of()));
  }
}
