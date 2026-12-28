package dev.jagt.orchestrator.notify.channel;

import static dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder.fixedConfigService;

import dev.jagt.orchestrator.config.outside.NotificationsConfig;
import dev.jagt.orchestrator.config.outside.NotificationsConfig.ChannelDef;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.ConfigFile;
import java.util.Map;

public record TestModelChannelsBuilder(
    ChannelDef chat, OrchestratorPaths paths, ChannelServers servers) {

  public ModelChannels build() {
    return new ModelChannels(
        fixedConfigService()
            .withConfig(
                ConfigFile.defaults()
                    .withNotifications(
                        NotificationsConfig.defaults().withChannels(Map.of("chat", chat))))
            .build(),
        paths,
        servers);
  }
}
