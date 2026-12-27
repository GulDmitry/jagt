package dev.jagt.orchestrator.notify.delivery;

import dev.jagt.orchestrator.notify.channel.ChannelDrivers;
import dev.jagt.orchestrator.notify.point.PointStands;
import dev.jagt.orchestrator.notify.route.Messages;
import dev.jagt.orchestrator.notify.route.Routes;
import dev.jagt.orchestrator.notify.route.Routes.Routed;
import dev.jagt.orchestrator.notify.template.RouteWhen;
import dev.jagt.orchestrator.notify.template.sphere.Values;
import dev.jagt.orchestrator.port.TaskStore;
import dev.jagt.orchestrator.port.channel.Attempt;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.channel.ChannelKind;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.task.TaskState;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * The one gate of a delivery: at send, on a fresh read, the point still stands and the route's
 * {@code when:} still holds. Else nothing is sent.
 */
@Component
public class SendGate {

  static final Duration MODEL_EXPIRES = Duration.ofMinutes(30);

  private final TaskStore tasks;
  private final PointStands stands;
  private final Routes routes;
  private final Messages messages;
  private final ChannelDrivers drivers;

  public SendGate(
      TaskStore tasks,
      PointStands stands,
      Routes routes,
      Messages messages,
      List<ChannelDriver> drivers) {
    this.tasks = tasks;
    this.stands = stands;
    this.routes = routes;
    this.messages = messages;
    this.drivers = new ChannelDrivers(drivers);
  }

  String kindOf(String channel) {
    return routes.channel(channel).map(ChannelAddress::kind).orElse("");
  }

  GateRead open(DeliveryRef ref, int number) {
    Optional<TaskState> task = tasks.task(ref.taskId());
    if (task.isEmpty()) {
      return new Shut("task gone");
    }
    if (task.get().round().toldOrNone().due().stream().noneMatch(ref::isOwed)) {
      return new Settled();
    }
    if (!stands.stands(task.get(), ref.point(), ref.key())) {
      return new Shut("point no longer stands");
    }
    Optional<Routed> routed =
        routes.of(ref.point()).stream()
            .filter(found -> found.channel().name().equals(ref.channel()))
            .findFirst();
    if (routed.isEmpty()) {
      return new Shut("route gone");
    }
    Notification sent = messages.notificationOf(ref.taskId(), task.get(), ref.point(), ref.key());
    Values values = messages.valuesOf(sent, task);
    if (!RouteWhen.holds(routed.get().when(), values)) {
      return new Shut("condition no longer holds");
    }
    return open(ref, number, routed.get(), sent, values);
  }

  private GateRead open(
      DeliveryRef ref, int number, Routed routed, Notification sent, Values values) {
    ChannelAddress address = routed.channel();
    Optional<ChannelDriver> driver = drivers.ofKind(address.kind()).stream().findFirst();
    if (driver.isEmpty()) {
      return new Shut("no driver of kind " + address.kind());
    }
    boolean model = ChannelKind.MODEL.equals(address.kind());
    Map<String, String> placeholders = model ? values.all() : Map.of();
    Attempt attempt = new Attempt(ref.deliveryKey(), number, false, placeholders);
    return new Open(
        driver.get(),
        address,
        messages.of(routed, sent, values, attempt),
        routed.expires().or(() -> model ? Optional.of(MODEL_EXPIRES) : Optional.empty()));
  }

  sealed interface GateRead {}

  record Open(
      ChannelDriver driver,
      ChannelAddress address,
      ChannelMessage message,
      Optional<Duration> expires)
      implements GateRead {}

  record Shut(String why) implements GateRead {}

  /** The delivery was answered since it was taken: nothing is left to send. */
  record Settled() implements GateRead {}
}
