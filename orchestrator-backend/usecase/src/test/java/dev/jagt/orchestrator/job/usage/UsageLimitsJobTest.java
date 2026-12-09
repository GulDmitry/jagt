package dev.jagt.orchestrator.job.usage;

import static dev.jagt.orchestrator.service.TestConfigPathsBuilder.configPaths;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.config.UsageLimitsProperties;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.service.usage.UsageLimits;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UsageLimitsJobTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-10-10T12:00:00Z"), ZoneOffset.UTC);

  @Test
  void tellsTheHumanWhenWindowCrossesThreshold(@TempDir Path root) {
    SubscriptionUsage usage =
        () ->
            new SubscriptionUsage.Read(
                new SubscriptionUsage.Snapshot(
                    List.of(new SubscriptionUsage.Window("week", 81, Optional.empty())),
                    Optional.empty()));
    Notifications notifications = mock(Notifications.class);

    new UsageLimitsJob(
            new UsageLimits(Optional.of(usage)),
            notifications,
            UsageLimitsProperties.defaults(),
            configPaths().withRoot(root).build().markerPaths(),
            CLOCK)
        .run();

    verify(notifications)
        .send(
            argThat(sent ->
                sent.topic() == Notification.Topic.USAGE
                    && "week window at 80%".equals(sent.title())));
  }

  @Test
  void tellsNothingWhenTheReadFailed(@TempDir Path root) {
    SubscriptionUsage usage = () -> new SubscriptionUsage.Unreadable("http 500");
    Notifications notifications = mock(Notifications.class);

    new UsageLimitsJob(
            new UsageLimits(Optional.of(usage)),
            notifications,
            UsageLimitsProperties.defaults(),
            configPaths().withRoot(root).build().markerPaths(),
            CLOCK)
        .run();

    verify(notifications, never()).send(any());
  }
}
