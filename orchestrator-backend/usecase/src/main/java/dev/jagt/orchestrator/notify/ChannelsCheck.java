package dev.jagt.orchestrator.notify;

import dev.jagt.orchestrator.notify.template.RouteProblems;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.StartupCheck;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.ChannelDef;
import dev.jagt.orchestrator.service.ConfigService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * A route or a channel in {@code jagt.yml} that nothing could tell through is refused, every
 * problem at once; a channel whose variable is unset is dropped and marked, and a route naming the
 * point of a disabled role is inert; both are said once.
 */
@Component
public class ChannelsCheck implements StartupCheck {

  private static final String NOTIFICATIONS = "orchestrator.notifications.";
  private static final String CHANNELS = NOTIFICATIONS + "channels.";

  private final ConfigService config;
  private final RouteProblems routes;
  private final List<ChannelDriver> drivers;
  private final DroppedChannels dropped;

  public ChannelsCheck(
      ConfigService config,
      RouteProblems routes,
      List<ChannelDriver> drivers,
      DroppedChannels dropped) {
    this.config = config;
    this.routes = routes;
    this.drivers = List.copyOf(drivers);
    this.dropped = dropped;
  }

  @Override
  public List<Problem> problems() {
    if (!config.fileExists()) {
      return List.of();
    }
    NotificationsConfig notifications = config.load().notifications();
    List<Problem> problems = new ArrayList<>();
    notifications.channelDefs().forEach((name, def) -> problems.addAll(channelProblems(name, def)));
    problems.addAll(routes.of(notifications));
    return problems;
  }

  @Override
  public List<Problem> notes() {
    if (!config.fileExists()) {
      return List.of();
    }
    NotificationsConfig notifications = config.load().notifications();
    List<Problem> notes = new ArrayList<>();
    Map<String, String> silent = dropped.of(notifications);
    silent.forEach((name, variable) ->
        notes.add(routes.droppedNote(notifications.routeDefs(), silent.keySet(), name, variable)));
    if (notifications.routeDefs().isEmpty()) {
      notes.add(
          new Problem(
              NOTIFICATIONS + "points",
              NOTIFICATIONS + "points routes no point, so nothing will be told"));
    }
    notes.addAll(
        routes.inert(
            notifications.routeDefs().keySet(),
            role -> config.load().role(role).enabledOrDefault()));
    return notes;
  }

  @Override
  public List<ReachLost> marks() {
    if (!config.fileExists()) {
      return List.of();
    }
    List<ReachLost> marks = new ArrayList<>();
    dropped
        .of(config.load().notifications())
        .forEach((name, variable) ->
            marks.add(
                new ReachLost(
                    ChannelPosts.DRIVER,
                    name,
                    List.of(),
                    name
                        + " tells nothing: the environment variable "
                        + variable
                        + " is not set")));
    return marks;
  }

  @Override
  public boolean machine() {
    return false;
  }

  private List<Problem> channelProblems(String name, @Nullable ChannelDef def) {
    String key = CHANNELS + name;
    String kind = def == null ? null : def.kind();
    if (def == null
        || kind == null
        || drivers.stream().noneMatch(driver -> driver.kind().equals(kind))) {
      return List.of(
          new Problem(
              key + ".kind",
              key + ".kind is '" + kind + "'; the kinds jagt can tell through are " + kinds()));
    }
    List<Problem> problems = new ArrayList<>();
    drivers.stream()
        .filter(driver -> driver.kind().equals(kind))
        .flatMap(driver -> driver.faults(addressOf(name, kind, def)).stream())
        .forEach(fault ->
            problems.add(
                new Problem(
                    key + "." + fault.setting(),
                    key + "." + fault.setting() + " " + fault.problem())));
    if (needsSecret(kind) && def.webhookEnv() == null) {
      problems.add(
          new Problem(key + ".webhookEnv", key + ".webhookEnv is missing, so nothing is posted"));
    }
    return problems;
  }

  private boolean needsSecret(String kind) {
    return drivers.stream().anyMatch(driver -> driver.kind().equals(kind) && driver.needsSecret());
  }

  private List<String> kinds() {
    return drivers.stream().map(ChannelDriver::kind).sorted().toList();
  }

  private static ChannelAddress addressOf(String name, String kind, ChannelDef def) {
    List<String> command = def.command();
    return new ChannelAddress(
        name,
        kind,
        def.webhookEnv() == null ? "" : def.webhookEnv(),
        command == null ? List.of() : command);
  }
}
