package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.config.AssistantTurnCaps;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.testing.FakeHost;
import dev.jagt.orchestrator.testing.FakeIntakeCadence;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import lombok.With;

@With
public record TestHeadlessClaudeBuilder(
    AssistantProperties breaker,
    AssistantProperties properties,
    AssistantTurnCaps turnCaps,
    int intakeMinutes,
    ClaudeProperties claude) {

  public static TestHeadlessClaudeBuilder headlessClaude() {
    return new TestHeadlessClaudeBuilder(
        AssistantProperties.empty(),
        AssistantProperties.empty(),
        new AssistantTurnCaps(Map.of()),
        10,
        ClaudeProperties.defaults());
  }

  public HeadlessClaude build(Processes runner, UsageTracker usage, ReadOnlyTools reads) {
    return new HeadlessClaude(
        new AssistantProcess(
            runner,
            new AssistantBreaker(
                breaker,
                Clock.fixed(Instant.parse("2026-10-23T10:00:00Z"), ZoneOffset.UTC),
                new ReachLedger()),
            FakeHost.machine(),
            new HeadlessReplies(usage)),
        claude,
        properties,
        new AssistantCallPolicy(
            turnCaps, new AssistantCacheTtl(new FakeIntakeCadence(intakeMinutes))),
        reads);
  }
}
