package dev.jagt.orchestrator.task.instruction;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class InstructionsProperties {

  @Property
  void noOwedAdditionIsLostUnderAnyInterleavingOfRelaysAndRounds(
      @ForAll("interleavings") List<InstructionsModel.Action> ops) {
    assertThat(
            ops.stream()
                .reduce(
                    InstructionsModel.empty(),
                    InstructionsProperties::stepAssertingOwedAdditionsStand,
                    (_, later) -> later))
        .isNotNull();
  }

  private static InstructionsModel stepAssertingOwedAdditionsStand(
      InstructionsModel model, InstructionsModel.Action op) {
    InstructionsModel next = model.apply(op);
    assertThat(next.everyOwedAdditionStands()).isTrue();
    return next;
  }

  @Property
  void everyDeliveryStateHasAnExitSoTellingThenReportingSettlesTheLedger(
      @ForAll("interleavings") List<InstructionsModel.Action> ops) {
    InstructionsModel settled =
        ops.stream()
            .reduce(InstructionsModel.empty(), InstructionsModel::apply, (_, later) -> later)
            .apply(new InstructionsModel.Action.Told())
            .apply(new InstructionsModel.Action.Taken());

    assertThat(settled.ledger().owed()).isFalse();
    assertThat(settled.ledger().unread()).isFalse();
  }

  @Provide
  Arbitrary<List<InstructionsModel.Action>> interleavings() {
    return InstructionsArbitraries.interleavings();
  }
}
