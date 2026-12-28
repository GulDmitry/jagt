package dev.jagt.orchestrator.notify.delivery;

import dev.jagt.orchestrator.notify.channel.ChannelDrivers;
import dev.jagt.orchestrator.notify.channel.ChannelPosts;
import dev.jagt.orchestrator.notify.route.Routes;
import dev.jagt.orchestrator.port.channel.Attempt;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.reach.Reach;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Sends one test point to the channel a human names: one try, no placeholders, nothing recorded.
 * Only a delivered answer ends the channel's board-head mark.
 */
@Component
public class SendProbe {

  static final String POINT = "test";

  private final Routes routes;
  private final ChannelDrivers drivers;
  private final Reach reach;

  public SendProbe(Routes routes, List<ChannelDriver> drivers, Reach reach) {
    this.routes = routes;
    this.drivers = new ChannelDrivers(drivers);
    this.reach = reach;
  }

  /** Every channel {@code jagt.yml} declares, by name. */
  public List<String> channelNames() {
    return routes.channelNames();
  }

  public Delivery send(String channel) {
    Optional<ChannelAddress> address = routes.channel(channel);
    if (address.isEmpty()) {
      return new Delivery.Failed(false, "no channel named " + channel);
    }
    Optional<ChannelDriver> driver = drivers.ofKind(address.get().kind()).stream().findFirst();
    if (driver.isEmpty()) {
      return new Delivery.Failed(false, "no driver of kind " + address.get().kind());
    }
    Delivery answer = DriverCall.answer(driver.get(), address.get(), message(channel), false);
    if (answer instanceof Delivery.Delivered) {
      reach.reached(ChannelPosts.DRIVER, channel);
    }
    return answer;
  }

  private static ChannelMessage message(String channel) {
    return new ChannelMessage(
        POINT,
        null,
        null,
        POINT,
        POINT,
        new Attempt(POINT + ":" + channel + ":" + UUID.randomUUID(), 1, true, Map.of()));
  }
}
