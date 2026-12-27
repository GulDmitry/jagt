package dev.jagt.orchestrator.notify.channel;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.service.Causes;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * Posts happen off the caller's thread with a bounded backlog: a hung channel costs a banner, not a
 * task. A post that did not land is tried again after 10 s, 20 s, then every 30 s, until one does.
 */
@Component
@Slf4j
public class ChannelPosts {

  public static final String DRIVER = "notification";

  private final Map<Key, Pending> pending = new ConcurrentHashMap<>();
  private final ChannelDrivers drivers;
  private final Reach reach;
  private final Executor delivery;
  private final ScheduledExecutorService retries;

  public ChannelPosts(
      List<ChannelDriver> drivers,
      Reach reach,
      @Qualifier("notificationDelivery") Executor delivery,
      @Qualifier("notificationRetries") ScheduledExecutorService retries) {
    this.drivers = new ChannelDrivers(drivers);
    this.reach = reach;
    this.delivery = delivery;
    this.retries = retries;
  }

  public void post(ChannelAddress address, ChannelMessage message) {
    Key key = new Key(address.name(), message.point(), String.valueOf(message.taskId()));
    if (pending.put(key, new Pending(address, message)) != null) {
      return;
    }
    submit(key, 0);
  }

  private void submit(Key key, int attempt) {
    try {
      delivery.execute(() -> attempt(key, attempt));
    } catch (RejectedExecutionException _) {
      Pending current = pending.get(key);
      if (current != null) {
        failed(key, current, attempt, "channel backed up");
      }
    }
  }

  private void attempt(Key key, int attempt) {
    Pending current = pending.get(key);
    if (current == null) {
      return;
    }
    ChannelAddress address = current.address();
    ChannelMessage message = current.message();
    Delivery answer;
    try {
      answer = driverOf(address).deliver(address, message);
    } catch (PortFailure failure) {
      failed(key, current, attempt, Causes.of(failure));
      return;
    }
    if (answer instanceof Delivery.Failed failure) {
      failed(key, current, attempt, failure.reason());
      return;
    }
    if (!pending.remove(key, current)) {
      submit(key, 0);
    }
    reach.reached(DRIVER, hostOf(address, message));
    log.atInfo()
        .setMessage("notification sent")
        .addKeyValue("channel", address.name())
        .addKeyValue("point", message.point())
        .addKeyValue("task", message.taskId())
        .addKeyValue("attempt", attempt + 1)
        .log();
  }

  private ChannelDriver driverOf(ChannelAddress address) {
    return drivers.ofKind(address.kind()).stream()
        .findFirst()
        .orElseThrow(() -> new PortFailure("no driver of kind " + address.kind()));
  }

  private void failed(Key key, Pending current, int attempt, String cause) {
    ChannelAddress address = current.address();
    ChannelMessage message = current.message();
    if (attempt == 0) {
      log.atWarn()
          .setMessage("notification not delivered")
          .addKeyValue("channel", address.name())
          .addKeyValue("point", message.point())
          .addKeyValue("task", message.taskId())
          .addKeyValue("cause", cause)
          .addKeyValue("effect", "tried again until it lands")
          .log();
    }
    reach.marked(
        new ReachLost(
                DRIVER,
                hostOf(address, message),
                List.of(),
                address.name() + " cannot tell " + message.point() + ": " + cause)
            .withNeed(ReachNeed.OPTIONAL));
    var _ =
        retries.schedule(
            () -> submit(key, attempt + 1), Backoff.seconds(attempt), TimeUnit.SECONDS);
  }

  private static String hostOf(ChannelAddress address, ChannelMessage message) {
    return address.name() + "/" + message.point();
  }

  private record Key(String channel, String point, String task) {}

  private record Pending(ChannelAddress address, ChannelMessage message) {}
}
