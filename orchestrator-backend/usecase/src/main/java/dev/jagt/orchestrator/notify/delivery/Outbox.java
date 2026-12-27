package dev.jagt.orchestrator.notify.delivery;

import dev.jagt.orchestrator.notify.delivery.SendGate.Open;
import dev.jagt.orchestrator.notify.delivery.SendGate.Settled;
import dev.jagt.orchestrator.notify.delivery.SendGate.Shut;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery.Delivered;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery.Failed;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery.Skipped;
import java.util.OptionalLong;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Sends each delivery on record as due, one at a time per channel, until its answer settles it. A
 * delivery is sent again only when its answer says so and its window is open. A retry inside a
 * window says nothing until the delivery ends; one with no window says so on its first failure.
 */
@Component
public class Outbox {

  private static final String EXPIRED = "expired";

  private final Set<DeliveryRef> inFlight = ConcurrentHashMap.newKeySet();
  private final ChannelLanes lanes;
  private final SendGate gate;
  private final DeliveryLedger ledger;
  private final DeliveryReports reports;
  private final RetryWindow retries;

  public Outbox(
      ChannelLanes lanes,
      SendGate gate,
      DeliveryLedger ledger,
      DeliveryReports reports,
      RetryWindow retries) {
    this.lanes = lanes;
    this.gate = gate;
    this.ledger = ledger;
    this.reports = reports;
    this.retries = retries;
  }

  /** Takes a delivery on record into its channel's lane; one already taken is left as it is. */
  public void resume(DeliveryRef ref) {
    if (inFlight.add(ref)) {
      lanes.run(ref.channel(), gate.kindOf(ref.channel()), () -> guarded(ref, 1));
    }
  }

  private void guarded(DeliveryRef ref, int number) {
    boolean retrying = false;
    try {
      retrying = attempt(ref, number);
    } finally {
      if (!retrying) {
        inFlight.remove(ref);
      }
    }
  }

  /** Whether the delivery waits for another try. */
  private boolean attempt(DeliveryRef ref, int number) {
    return switch (gate.open(ref, number)) {
      case Shut shut -> {
        ledger.settle(ref);
        reports.dropped(ref, shut.why());
        yield false;
      }
      case Settled _ -> false;
      case Open open ->
          answer(
              ref,
              number,
              open,
              DriverCall.answer(open.driver(), open.address(), open.message(), true));
      case null -> throw new IllegalStateException("no gate read");
    };
  }

  private boolean answer(DeliveryRef ref, int number, Open open, Delivery answer) {
    return switch (answer) {
      case Delivered _ -> {
        ledger.settle(ref);
        reports.delivered(ref, number);
        yield false;
      }
      case Skipped skipped -> {
        ledger.settle(ref);
        reports.skipped(ref, skipped.reason());
        yield false;
      }
      case Failed failed -> failed(ref, number, open, failed);
      case null -> throw new IllegalStateException("the channel answered nothing");
    };
  }

  private boolean failed(DeliveryRef ref, int number, Open open, Failed failed) {
    OptionalLong delay =
        failed.retry() ? retries.delayAfter(number, ref, open.expires()) : OptionalLong.empty();
    if (delay.isPresent()) {
      if (open.expires().isEmpty()) {
        reports.retrying(ref, number, failed.reason());
      }
      lanes.runLater(
          ref.channel(), open.address().kind(), delay.getAsLong(), () -> guarded(ref, number + 1));
      return true;
    }
    ledger.settle(ref);
    reports.notDelivered(ref, failed.retry() ? EXPIRED : failed.reason());
    return false;
  }
}
