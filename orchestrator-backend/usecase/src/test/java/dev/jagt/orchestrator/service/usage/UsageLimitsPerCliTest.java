package dev.jagt.orchestrator.service.usage;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class UsageLimitsPerCliTest {

  private static final Instant NOW = Instant.parse("2026-12-18T10:00:00Z");

  private final SubscriptionUsage claude = () -> new SubscriptionUsage.Unreadable("claude");
  private final SubscriptionUsage codex = () -> new SubscriptionUsage.Unreadable("codex");
  private final UsageLimits limits = new UsageLimits(Optional.of(claude));

  @Test
  void readsTheLimitOfTheCliTheSessionRunsIn() {
    Optional<UsageLimits.Reading> reading = limits.refresh(NOW, Optional.of(codex));

    assertThat(reading.orElseThrow().answer()).isEqualTo(codex.read());
  }

  @Test
  void keepsTheLastReadingOfTheRunningCliWhenAnotherCliIsRead() {
    limits.refresh(NOW, Optional.of(codex));

    assertThat(limits.last()).isEmpty();
  }

  @Test
  void readsTheLimitOfTheRunningCliWhenTheSessionRecordedNone() {
    Optional<UsageLimits.Reading> reading = limits.refresh(NOW, Optional.empty());

    assertThat(reading.orElseThrow().answer()).isEqualTo(claude.read());
  }

  @Test
  void keepsTheReadingOfTheRunningCliWhenTheSessionRanInIt() {
    limits.refresh(NOW, Optional.of(claude));

    assertThat(limits.last()).isPresent();
  }
}
