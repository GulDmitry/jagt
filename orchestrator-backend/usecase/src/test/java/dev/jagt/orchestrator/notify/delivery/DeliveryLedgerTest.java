package dev.jagt.orchestrator.notify.delivery;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.notify.point.PointCatalogue.Standing;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ToldOnce.Due;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DeliveryLedgerTest {

  @TempDir private Path root;
  private final FakeClock clock = new FakeClock();
  private final Standing deployed = new Standing(Point.DEPLOYED, "k1");
  private StateService state;
  private DeliveryLedger ledger;

  @BeforeEach
  void aTaskOnRecord() {
    state = stateService().withRoot(root).build();
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());
    ledger = new DeliveryLedger(state, clock);
  }

  @Test
  void recordsTheStandingDueForEachChannelFromTheMomentItWasAdmitted() {
    long now = clock.millis();

    List<Due> fresh = ledger.admit("ABC-1", deployed, List.of("chat", "desk"), false);

    List<Due> expected =
        List.of(new Due("deployed", "chat", "k1", now), new Due("deployed", "desk", "k1", now));
    assertThat(fresh).isEqualTo(expected);
    assertThat(state.task("ABC-1").orElseThrow().round().toldOrNone().due()).isEqualTo(expected);
  }

  @Test
  void returnsOnlyTheChannelsNotYetOnRecord() {
    ledger.admit("ABC-1", deployed, List.of("chat"), false);

    List<Due> fresh = ledger.admit("ABC-1", deployed, List.of("chat", "desk"), false);

    assertThat(fresh).extracting(Due::channel).containsExactly("desk");
  }

  @Test
  void leavesPointUntoldWhileChannelWaits() {
    ledger.admit("ABC-1", deployed, List.of("chat"), false);

    assertThat(state.task("ABC-1").orElseThrow().round().toldOrNone().saidPoint("deployed", "k1"))
        .isFalse();
  }

  @Test
  void tellsThePointOnceEveryChannelIsOnRecord() {
    ledger.admit("ABC-1", deployed, List.of("chat"), true);

    assertThat(state.task("ABC-1").orElseThrow().round().toldOrNone().saidPoint("deployed", "k1"))
        .isTrue();
  }

  @Test
  void tellsThePointToNobodyWhereItStoodAtTheFirstRead() {
    ledger.told("ABC-1", deployed);

    var told = state.task("ABC-1").orElseThrow().round().toldOrNone();
    assertThat(told.saidPoint("deployed", "k1")).isTrue();
    assertThat(told.due()).isEmpty();
  }

  @Test
  void settlesOnlyTheDeliveryItNames() {
    ledger.admit("ABC-1", deployed, List.of("chat", "desk"), false);

    ledger.settle(new DeliveryRef("ABC-1", "deployed", "chat", "k1", clock.millis()));

    assertThat(state.task("ABC-1").orElseThrow().round().toldOrNone().due())
        .extracting(Due::channel)
        .containsExactly("desk");
  }
}
