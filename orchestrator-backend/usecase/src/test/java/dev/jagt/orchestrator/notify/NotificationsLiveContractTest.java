package dev.jagt.orchestrator.notify;

import static dev.jagt.orchestrator.notify.TestChannelDefBuilder.channelDef;
import static dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder.fixedConfigService;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.notify.channel.ChannelPosts;
import dev.jagt.orchestrator.notify.channel.DroppedChannels;
import dev.jagt.orchestrator.notify.route.Messages;
import dev.jagt.orchestrator.notify.route.Routes;
import dev.jagt.orchestrator.notify.template.Placeholders;
import dev.jagt.orchestrator.port.TaskStore;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.NotificationSink;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.RouteDef;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.log.BoardUrl;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.core.env.StandardEnvironment;

class NotificationsLiveContractTest extends NotificationsContractTest {

  @Override
  NotificationSink sinkRouting(String point, List<ChannelAddress> channels, ChannelPosts posts) {
    NotificationsConfig notifications =
        new NotificationsConfig(
            Map.of(
                "desktop", channelDef().withKind("fake").build(),
                "team", channelDef().withKind("fake").build()),
            Map.of(
                point,
                channels.stream()
                    .map(channel -> new RouteDef(channel.name(), "{title}", "{body}", null, null))
                    .toList()),
            null);
    ConfigService config =
        fixedConfigService()
            .withConfig(ConfigFile.defaults().withNotifications(notifications))
            .build();
    Routes routes = new Routes(config, new DroppedChannels(new StandardEnvironment()));
    TaskStore tasks = mock(TaskStore.class);
    when(tasks.task("ABC-42")).thenReturn(Optional.empty());
    return new Notifications(
        routes,
        new Messages(
            new Placeholders(
                mock(BoardUrl.class), mock(NextMove.class), config, mock(CodeHost.class))),
        posts,
        tasks);
  }
}
