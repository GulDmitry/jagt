package dev.jagt.orchestrator.notify;

import static dev.jagt.orchestrator.notify.TestChannelDefBuilder.channelDef;

import dev.jagt.orchestrator.config.outside.NotificationsConfig;
import dev.jagt.orchestrator.config.outside.NotificationsConfig.RouteDef;
import dev.jagt.orchestrator.service.ConfigFile;
import java.util.List;
import java.util.Map;

public record TestModelRoutesBuilder() {

  public static TestModelRoutesBuilder modelRoutes() {
    return new TestModelRoutesBuilder();
  }

  public ConfigFile build(RouteDef route) {
    return ConfigFile.defaults()
        .withNotifications(
            NotificationsConfig.defaults()
                .withChannels(Map.of("chat", channelDef().withKind("model").build()))
                .withPoints(Map.of("deployed", List.of(route))));
  }
}
