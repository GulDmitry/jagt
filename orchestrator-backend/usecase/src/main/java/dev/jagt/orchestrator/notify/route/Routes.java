package dev.jagt.orchestrator.notify.route;

import dev.jagt.orchestrator.notify.channel.ChannelAddresses;
import dev.jagt.orchestrator.notify.channel.DroppedChannels;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.ChannelDef;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.RouteDef;
import dev.jagt.orchestrator.service.ConfigService;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Where a point is told: each channel it is routed to, with that route's own title and text. */
@Component
public class Routes {

  private final ConfigService config;
  private final DroppedChannels dropped;

  public Routes(ConfigService config, DroppedChannels dropped) {
    this.config = config;
    this.dropped = dropped;
  }

  public List<Routed> of(String point) {
    NotificationsConfig notifications = config.load().notifications();
    Set<String> silent = dropped.of(notifications).keySet();
    List<Routed> routed = new ArrayList<>();
    for (RouteDef route : notifications.routeDefs().getOrDefault(point, List.of())) {
      if (silent.contains(route.channel())) {
        continue;
      }
      address(notifications, route.channel())
          .ifPresent(channel ->
              routed.add(
                  new Routed(
                      channel,
                      orEmpty(route.title()),
                      orEmpty(route.text()),
                      route.whenEntries(),
                      route.expiresWindow())));
    }
    return routed;
  }

  /** Every channel {@code jagt.yml} declares, by name. */
  public List<String> channelNames() {
    return config.load().notifications().channelDefs().keySet().stream().sorted().toList();
  }

  /** The channel the human named, whether or not a point is routed to it. */
  public Optional<ChannelAddress> channel(String name) {
    return address(config.load().notifications(), name);
  }

  private static Optional<ChannelAddress> address(
      NotificationsConfig notifications, @Nullable String name) {
    ChannelDef def = name == null ? null : notifications.channelDefs().get(name);
    String kind = def == null ? null : def.kind();
    if (name == null || def == null || kind == null) {
      return Optional.empty();
    }
    return Optional.of(ChannelAddresses.of(name, kind, def));
  }

  private static String orEmpty(@Nullable String text) {
    return text == null ? "" : text;
  }

  /** The templates are filled by {@link Messages}, {@code when} is held by {@link RouteWhen}. */
  public record Routed(
      ChannelAddress channel,
      String title,
      String text,
      Map<String, String> when,
      Optional<Duration> expires) {}
}
