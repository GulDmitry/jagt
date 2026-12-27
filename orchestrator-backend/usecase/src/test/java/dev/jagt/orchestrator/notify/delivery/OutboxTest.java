package dev.jagt.orchestrator.notify.delivery;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.notify.delivery.SendGate.Open;
import dev.jagt.orchestrator.notify.point.PointCatalogue.Standing;
import dev.jagt.orchestrator.port.channel.Attempt;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeChannelDriver;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OutboxTest {

  @TempDir private Path root;
  private final FakeClock clock = new FakeClock();
  private final FakeChannelDriver driver = new FakeChannelDriver();
  private final ScheduledExecutorService timer = mock(ScheduledExecutorService.class);
  private final SendGate gate = mock(SendGate.class);
  private final DeliveryReports reports = mock(DeliveryReports.class);
  private final DeliveryRef ref =
      new DeliveryRef("ABC-1", "deployed", "chat", "k1", clock.millis());
  private final ChannelAddress chat =
      new ChannelAddress("chat", FakeChannelDriver.KIND, "", List.of());
  private final ChannelMessage message =
      new ChannelMessage("deployed", "ABC-1", "p1", "t", "x", Attempt.untracked());
  private StateService state;
  private Outbox outbox;

  @BeforeEach
  void aDeliveryDueOnRecord() {
    state = stateService().withRoot(root).build();
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());
    DeliveryLedger ledger = new DeliveryLedger(state, clock);
    ledger.admit("ABC-1", new Standing(Point.DEPLOYED, "k1"), List.of("chat"), false);
    outbox =
        new Outbox(
            new ChannelLanes(Runnable::run, Runnable::run, timer),
            gate,
            ledger,
            reports,
            new RetryWindow(clock));
    when(gate.open(ref, 1)).thenReturn(new Open(driver, chat, message, Optional.empty()));
  }

  @Test
  void sendsDeliveryAgainWhenItIsTakenAgainAfterItWasDelivered() {
    outbox.resume(ref);
    outbox.resume(ref);

    assertThat(driver.delivered()).hasSize(2);
  }

  @Test
  void sendsDeliveryAgainWhenItIsTakenAgainAfterItSettledAsNotDelivered() {
    driver.answering(new Delivery.Failed(false, "answer invalid"));

    outbox.resume(ref);
    outbox.resume(ref);

    assertThat(driver.delivered()).hasSize(2);
  }

  @Test
  void sendsDeliveryOnceWhileItsRetryWaits() {
    driver.answering(new Delivery.Failed(true, "busy"));

    outbox.resume(ref);
    outbox.resume(ref);

    assertThat(driver.delivered()).hasSize(1);
    verify(timer).schedule(any(Runnable.class), eq(10L), eq(TimeUnit.SECONDS));
  }

  @Test
  void settlesAndSaysSoWhenTheChannelSkipsTheDelivery() {
    driver.answering(new Delivery.Skipped("already posted"));

    outbox.resume(ref);

    verify(reports).skipped(ref, "already posted");
    assertThat(state.task("ABC-1").orElseThrow().round().toldOrNone().due()).isEmpty();
  }

  @Test
  void reportsTheFirstFailedTryWhereNoWindowIsOpen() {
    driver.answering(new Delivery.Failed(true, "busy"));

    outbox.resume(ref);

    verify(reports).retrying(ref, 1, "busy");
  }

  @Test
  void reportsNoFailedTryWhileItsWindowIsOpen() {
    when(gate.open(ref, 1))
        .thenReturn(new Open(driver, chat, message, Optional.of(Duration.ofMinutes(20))));
    driver.answering(new Delivery.Failed(true, "busy"));

    outbox.resume(ref);

    verify(reports, never()).retrying(any(), eq(1), any());
  }
}
