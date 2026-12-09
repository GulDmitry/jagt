package dev.jagt.orchestrator.e2e;

import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.adapter.herdr.HerdrApi;
import dev.jagt.orchestrator.adapter.herdr.HerdrProperties;
import dev.jagt.orchestrator.adapter.herdr.HerdrReads;
import dev.jagt.orchestrator.adapter.herdr.HerdrSessionHost;
import dev.jagt.orchestrator.adapter.herdr.UnixHerdrWire;
import dev.jagt.orchestrator.adapter.host.SystemHost;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.SessionHost;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import java.nio.file.Path;
import java.time.Clock;
import lombok.Getter;

@Getter
public final class FakeHerdrHostWorld {

  private final SessionHost host;

  FakeHerdrHostWorld(Path root, Processes processes, AgentRuntime agentRuntime) {
    HerdrApi api =
        new HerdrApi(
            new SystemHost(), new HerdrProperties("herdr", ""), processes, new UnixHerdrWire());
    host =
        new HerdrSessionHost(
            api,
            new HerdrReads(api, mock(Clock.class)),
            new FakeSessionEnvironmentWorld(root).getEnvironment(),
            mock(TerminalDriver.class),
            agentRuntime);
  }
}
