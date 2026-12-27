package dev.jagt.orchestrator.notify.channel;

import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.ChannelDef;
import java.util.List;

/** The one place a channel as written in {@code jagt.yml} becomes the address a driver gets. */
public final class ChannelAddresses {

  private ChannelAddresses() {}

  public static ChannelAddress of(String name, String kind, ChannelDef def) {
    List<String> command = def.command();
    return new ChannelAddress(
        name,
        kind,
        def.webhookEnv() == null ? "" : def.webhookEnv(),
        command == null ? List.of() : command);
  }
}
