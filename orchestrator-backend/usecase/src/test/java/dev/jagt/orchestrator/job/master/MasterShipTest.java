package dev.jagt.orchestrator.job.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.service.master.ShipResult;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MasterShipTest {

  private final ShipDue due = mock(ShipDue.class);
  private final MasterPress press = mock(MasterPress.class);
  private final ShipRecord record = mock(ShipRecord.class);
  private final ShipContent content = mock(ShipContent.class);

  @Test
  void shipsTaskThatHoldsWork() {
    TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(due.notDueBecause("ABC-1", task)).thenReturn(Optional.empty());
    when(press.press("ABC-1", task, TaskAction.SHIP)).thenReturn(true);

    ShipResult shipped = new MasterShip(due, press, record, content).ship("ABC-1", task);

    assertThat(shipped).isEqualTo(ShipResult.SHIPPED);
  }

  @Test
  void leavesTaskNoShipIsDueOnForTheHuman() {
    TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();

    when(due.notDueBecause("ABC-1", task)).thenReturn(Optional.of(ShipResult.HOLDS_EVERYTHING));

    ShipResult shipped = new MasterShip(due, press, record, content).ship("ABC-1", task);

    assertThat(shipped).isEqualTo(ShipResult.HOLDS_EVERYTHING);
    verify(press, never()).press(anyString(), any(), any());
  }

  @Test
  void pressesDeployWithoutTheShipChecks() {
    TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED).build();
    when(press.press("ABC-1", task, TaskAction.DEPLOY)).thenReturn(true);

    boolean pressed =
        new MasterShip(due, press, record, content).press("ABC-1", task, TaskAction.DEPLOY);

    assertThat(pressed).isTrue();
    verify(due, never()).notDueBecause(anyString(), any());
  }

  @Test
  void leavesDeployTheMasterWasRefusedUnpressed() {
    TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED).build();
    when(press.press("ABC-1", task, TaskAction.DEPLOY)).thenReturn(false);

    boolean pressed =
        new MasterShip(due, press, record, content).press("ABC-1", task, TaskAction.DEPLOY);

    assertThat(pressed).isFalse();
  }

  @Test
  void standsOnTheContentTheShipWouldDeliver() {
    TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(content.of(task)).thenReturn(Optional.of("tree"));

    Optional<String> standing = new MasterShip(due, press, record, content).standing(task);

    assertThat(standing).contains("tree");
  }

  @Test
  void pressRecordsTheTreeItShipped() {
    TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(due.notDueBecause("ABC-1", task)).thenReturn(Optional.empty());
    when(press.press("ABC-1", task, TaskAction.SHIP)).thenReturn(true);

    new MasterShip(due, press, record, content).ship("ABC-1", task);

    verify(record).pressedOn("ABC-1", task);
  }

  @Test
  void recordsNothingWhereThePressWasRefused() {
    TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(press.press("ABC-1", task, TaskAction.SHIP)).thenReturn(false);

    ShipResult shipped = new MasterShip(due, press, record, content).ship("ABC-1", task);

    assertThat(shipped).isEqualTo(ShipResult.REFUSED);
    verify(record, never()).pressedOn(anyString(), any());
  }
}
