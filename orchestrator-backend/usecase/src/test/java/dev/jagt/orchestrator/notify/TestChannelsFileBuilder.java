package dev.jagt.orchestrator.notify;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.ChannelDef;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.RouteDef;
import dev.jagt.orchestrator.service.ConfigFile.RoleConfig;
import java.util.List;
import java.util.Map;
import lombok.With;

@With
public record TestChannelsFileBuilder(
    Map<String, ChannelDef> channels,
    Map<String, List<RouteDef>> points,
    Map<String, RoleConfig> roles) {

  public static TestChannelsFileBuilder channelsFile() {
    return new TestChannelsFileBuilder(Map.of(), Map.of(), Map.of());
  }

  public static TestChannelsFileBuilder acceptanceRouteFile() {
    return new TestChannelsFileBuilder(
        Map.of("desktop", TestChannelDefBuilder.channelDef().withKind("desktop").build()),
        Map.of("acceptance-passed", List.of(new RouteDef("desktop", "t", "x", null, null))),
        Map.of("acceptance", new RoleConfig(true, null)));
  }

  public static TestChannelsFileBuilder acceptanceRouteFileOfDisabledRole() {
    return acceptanceRouteFile().withRoles(Map.of("acceptance", new RoleConfig(false, null)));
  }

  public ConfigFile build() {
    return ConfigFile.defaults()
        .withNotifications(NotificationsConfig.defaults().withChannels(channels).withPoints(points))
        .withRoles(roles);
  }
}
