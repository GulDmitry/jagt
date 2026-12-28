package dev.jagt.orchestrator.adapter.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class UsageReadTest {

  private final UsageEndpoint endpoint = mock(UsageEndpoint.class);
  private final URI url = URI.create("https://usage.example/usage");

  @Test
  void logsWarnNotErrorOnceWhenTheReadIsRateLimited() {
    when(endpoint.get(any(), anyMap()))
        .thenReturn(new UsageEndpoint.RateLimited(Instant.parse("2026-10-10T12:05:00Z"), true));

    try (FakeLogCapture log = new FakeLogCapture(UsageRead.class)) {
      var answer =
          UsageRead.of(
              new OauthCredential.Token("tok-abc", ""),
              endpoint,
              url,
              "cli",
              _ -> Map.of(),
              _ -> new SubscriptionUsage.NoSubscription());

      assertThat(answer)
          .isEqualTo(new SubscriptionUsage.Unreadable("rate limited until 2026-10-10T12:05:00Z"));
      assertThat(log.events()).hasSize(1);
      assertThat(log.events().getFirst().getLevel()).isEqualTo(Level.WARN);
    }
  }

  @Test
  void logsNothingWhileTheCooldownRefusesTheRead() {
    when(endpoint.get(any(), anyMap()))
        .thenReturn(new UsageEndpoint.RateLimited(Instant.parse("2026-10-10T12:05:00Z"), false));

    try (FakeLogCapture log = new FakeLogCapture(UsageRead.class)) {
      UsageRead.of(
          new OauthCredential.Token("tok-abc", ""),
          endpoint,
          url,
          "cli",
          _ -> Map.of(),
          _ -> new SubscriptionUsage.NoSubscription());

      assertThat(log.events()).isEmpty();
    }
  }

  static Stream<Arguments> failuresOtherThanRateLimits() {
    return Stream.of(
        Arguments.of(
            new UsageEndpoint.Refused(500, "http 500"), new SubscriptionUsage.NoSubscription()),
        Arguments.of(new UsageEndpoint.Body("{}"), new SubscriptionUsage.Unreadable("bad body")));
  }

  @ParameterizedTest
  @MethodSource("failuresOtherThanRateLimits")
  void logsErrorWhenTheReadFailsForAnotherReason(
      UsageEndpoint.Reply reply, SubscriptionUsage.Answer parsed) {
    when(endpoint.get(any(), anyMap())).thenReturn(reply);

    try (FakeLogCapture log = new FakeLogCapture(UsageRead.class)) {
      UsageRead.of(
          new OauthCredential.Token("tok-abc", ""),
          endpoint,
          url,
          "cli",
          _ -> Map.of(),
          _ -> parsed);

      assertThat(log.events()).hasSize(1);
      assertThat(log.events().getFirst().getLevel()).isEqualTo(Level.ERROR);
    }
  }

  @Test
  void logsNothingWhenTheBodyParses() {
    when(endpoint.get(any(), anyMap())).thenReturn(new UsageEndpoint.Body("{}"));

    try (FakeLogCapture log = new FakeLogCapture(UsageRead.class)) {
      UsageRead.of(
          new OauthCredential.Token("tok-abc", ""),
          endpoint,
          url,
          "cli",
          _ -> Map.of(),
          _ -> new SubscriptionUsage.NoSubscription());

      assertThat(log.events()).isEmpty();
    }
  }
}
