package dev.jagt.orchestrator.job.usage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.config.UsageLimitsProperties;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.service.usage.UsageLimits;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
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
            new UsageAlerts(List.of(80, 95), List.of(), root.resolve("usage-alerts")),
            CLOCK)
        .run();

    verify(notifications)
        .send(
            argThat(sent ->
                sent.topic() == Notification.Topic.USAGE
                    && "week window at 80%".equals(sent.title())));
  }

  @Test
  @Tag("scenario:usage-limits/the-alert-record-cannot-be-written")
  void faultsAfterTellingWhenTheAlertLevelsCannotBeKept(@TempDir Path root) throws IOException {
    Path blocker = Files.writeString(root.resolve("blocker"), "a file");
    SubscriptionUsage usage =
        () ->
            new SubscriptionUsage.Read(
                new SubscriptionUsage.Snapshot(
                    List.of(new SubscriptionUsage.Window("week", 96, Optional.empty())),
                    Optional.empty()));
    Notifications notifications = mock(Notifications.class);

    JobOutcome outcome =
        new UsageLimitsJob(
                new UsageLimits(Optional.of(usage)),
                notifications,
                UsageLimitsProperties.defaults(),
                new UsageAlerts(List.of(80, 95), List.of(), blocker.resolve("usage-alerts")),
                CLOCK)
            .run();

    assertThat(outcome).isInstanceOf(JobOutcome.Faulted.class);
    verify(notifications).send(argThat(sent -> "week window at 95%".equals(sent.title())));
  }

  @Test
  void tellsNothingWhenTheReadFailed(@TempDir Path root) {
    SubscriptionUsage usage = () -> new SubscriptionUsage.Unreadable("http 500");
    Notifications notifications = mock(Notifications.class);

    new UsageLimitsJob(
            new UsageLimits(Optional.of(usage)),
            notifications,
            UsageLimitsProperties.defaults(),
            new UsageAlerts(List.of(80, 95), List.of(), root.resolve("usage-alerts")),
            CLOCK)
        .run();

    verify(notifications, never()).send(any());
  }
}
