package dev.jagt.orchestrator.notify;

import static dev.jagt.orchestrator.notify.TestPlaceholdersBuilder.placeholders;
import static dev.jagt.orchestrator.notify.TestRoutedConfigBuilder.routedConfig;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.notify.channel.ChannelPosts;
import dev.jagt.orchestrator.notify.channel.DroppedChannels;
import dev.jagt.orchestrator.notify.route.Messages;
import dev.jagt.orchestrator.notify.route.Routes;
import dev.jagt.orchestrator.port.TaskStore;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.RouteDef;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.log.BoardUrl;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.env.StandardEnvironment;

class NotificationsWhenTest {

  private final ChannelPosts posts = mock(ChannelPosts.class);

  @ParameterizedTest
  @CsvSource({"2 orphans,1", "5 orphans,0"})
  void postsPointOfNoTaskOnlyWhereTheWhenEntryHolds(String body, int posted) {
    var config =
        routedConfig()
            .withPoints(List.of("housekeeping"))
            .withRoutes(
                List.of(new RouteDef("chat", "t", "{body}", Map.of("body", "2 orphans"), null)))
            .build();
    var notifications =
        new Notifications(
            new Routes(config, new DroppedChannels(new StandardEnvironment())),
            new Messages(placeholders().build(new BoardUrl("8290", ""), mock(NextMove.class))),
            posts,
            mock(TaskStore.class));

    notifications.send(Notification.housekeeping("housekeeping", "found", body));

    verify(posts, times(posted)).post(any(), any());
  }
}
