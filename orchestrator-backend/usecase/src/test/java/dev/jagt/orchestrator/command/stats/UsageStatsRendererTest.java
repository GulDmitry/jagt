package dev.jagt.orchestrator.command.stats;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.service.usage.UsageLimits;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class UsageStatsRendererTest {

  @Test
  void showsEachWindowWithItsUseAndResetAndThePaidSpend() {
    var snapshot =
        new SubscriptionUsage.Snapshot(
            List.of(
                new SubscriptionUsage.Window(
                    "5h", 82, Optional.of(Instant.parse("2026-10-10T16:00:00Z")))),
            Optional.of(
                new SubscriptionUsage.Paid(
                    Optional.of(new BigDecimal("12.5")),
                    Optional.of(new BigDecimal("500")),
                    "USD",
                    Optional.empty())));

    String out =
        UsageStatsRenderer.limits(
            Optional.of(
                new UsageLimits.Reading(
                    new SubscriptionUsage.Read(snapshot), Instant.parse("2026-10-10T14:02:00Z"))));

    assertThat(out)
        .contains("subscription limits, read Sat 14:02")
        .containsPattern("5h +82%  Sat 16:00")
        .containsPattern("paid usage +12.50 of 500.00 USD");
  }

  @Test
  void saysCouldNotReadAndWhyWhenTheReadFailed() {
    String out =
        UsageStatsRenderer.limits(
            Optional.of(
                new UsageLimits.Reading(
                    new SubscriptionUsage.Unreadable("http 500"),
                    Instant.parse("2026-10-10T14:02:00Z"))));

    assertThat(out).isEqualTo("subscription limits, read Sat 14:02: could not read, http 500\n\n");
  }

  @Test
  void showsNoLimitsSectionBeforeAnythingWasRead() {
    String out = UsageStatsRenderer.limits(Optional.empty());

    assertThat(out).isEmpty();
  }
}
