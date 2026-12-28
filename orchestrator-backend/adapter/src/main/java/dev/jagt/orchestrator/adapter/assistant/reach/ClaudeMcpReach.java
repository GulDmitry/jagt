package dev.jagt.orchestrator.adapter.assistant.reach;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.port.agent.mcp.McpHealth;
import dev.jagt.orchestrator.port.reach.Reach;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ClaudeMcpReach implements BackgroundJob {

  /** Each probe starts every configured server. */
  private static final Duration WATCH_EVERY = Duration.ofMinutes(10);

  private final Reach reach;
  private final McpHealth health;
  private final Clock clock;

  private Instant watchedAt = Instant.EPOCH;

  @Override
  public String id() {
    return "claude-mcp-reach";
  }

  @Override
  public String describe() {
    return "asks the CLI about its MCP servers: every minute while one is down, else every ten";
  }

  @Override
  public Duration every() {
    return Duration.ofMinutes(1);
  }

  @Override
  public JobOutcome run() {
    if (reach.standing().stream()
        .anyMatch(lost -> ClaudeMcpHealthProbe.DRIVER.equals(lost.driver()))) {
      health.verdictNow();
      watchedAt = clock.instant();
    } else if (!clock.instant().isBefore(watchedAt.plus(WATCH_EVERY))) {
      health.verdict();
      watchedAt = clock.instant();
    }
    return JobOutcome.ran();
  }
}
