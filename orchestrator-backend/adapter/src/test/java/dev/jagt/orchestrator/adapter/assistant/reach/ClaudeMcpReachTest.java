package dev.jagt.orchestrator.adapter.assistant.reach;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.port.agent.mcp.RequiredMcpServer;
import dev.jagt.orchestrator.port.agent.mcp.RequiredMcpServers;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClaudeMcpReachTest {

  private final Clock clock = new FakeClock(Instant.parse("2026-11-25T10:00:00Z"));

  @Test
  void theStandingMarkClearsOnTheNextRereadOnceTheServerIsBack() {
    ProcessRunner runner = mock(ProcessRunner.class);
    when(runner.run(any(Path.class), any(Duration.class), any()))
        .thenReturn(
            new Processes.Result(
                0,
                "acme tracker: https://mcp.example.com/mcp (HTTP) - ! Needs authentication\n",
                ""),
            new Processes.Result(
                0, "acme tracker: https://mcp.example.com/mcp (HTTP) - ✔ Connected\n", ""));
    RequiredMcpServers required = mock(RequiredMcpServers.class);
    when(required.all()).thenReturn(List.of(new RequiredMcpServer("tracker", "", "acme tracker")));
    ReachLedger reach = new ReachLedger();
    ClaudeMcpHealthProbe probe =
        new ClaudeMcpHealthProbe(
            runner,
            new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
            required,
            reach,
            FakeHost.machine());
    probe.verdict();

    new ClaudeMcpReach(reach, probe, clock).run();

    assertThat(reach.standing()).isEmpty();
  }

  @Test
  void theBoardNamesTheSeamAndServerNeedingLoginBeforeAnyReadFailed() {
    ProcessRunner runner = mock(ProcessRunner.class);
    when(runner.run(any(Path.class), any(Duration.class), any()))
        .thenReturn(
            new Processes.Result(
                0,
                "acme tracker: https://mcp.example.com/mcp (HTTP) - ! Needs authentication\n",
                ""));
    RequiredMcpServers required = mock(RequiredMcpServers.class);
    when(required.all()).thenReturn(List.of(new RequiredMcpServer("tracker", "", "acme tracker")));
    ReachLedger reach = new ReachLedger();

    new ClaudeMcpReach(
            reach,
            new ClaudeMcpHealthProbe(
                runner,
                new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
                required,
                reach,
                FakeHost.machine()),
            clock)
        .run();

    assertThat(reach.standing())
        .extracting(ReachLost::said)
        .containsExactly(
            "MCP server down: acme tracker (Needs authentication), read through by tracker");
  }

  @Test
  void noServerIsStartedAgainWithinTenMinutesWhileAllAreConnected() {
    ProcessRunner runner = mock(ProcessRunner.class);
    when(runner.run(any(Path.class), any(Duration.class), any()))
        .thenReturn(new Processes.Result(0, "context7: npx - ✔ Connected\n", ""));
    RequiredMcpServers required = mock(RequiredMcpServers.class);
    when(required.all()).thenReturn(List.of(new RequiredMcpServer("tracker", "", "context7")));
    ReachLedger reach = new ReachLedger();
    ClaudeMcpReach job =
        new ClaudeMcpReach(
            reach,
            new ClaudeMcpHealthProbe(
                runner,
                new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
                required,
                reach,
                FakeHost.machine()),
            clock);

    job.run();
    job.run();

    verify(runner, times(1)).run(any(Path.class), any(Duration.class), any());
  }

  @Test
  void aLostReachOfAnotherDriverDoesNotMakeTheServersBeAskedAtOnce() {
    ClaudeMcpHealthProbe probe = mock(ClaudeMcpHealthProbe.class);
    ReachLedger reach = new ReachLedger();
    reach.lost(new ReachLost("otlp", "collector", List.of(), "collector down"));

    new ClaudeMcpReach(reach, probe, clock).run();

    verify(probe, never()).verdictNow();
    verify(probe).verdict();
  }
}
