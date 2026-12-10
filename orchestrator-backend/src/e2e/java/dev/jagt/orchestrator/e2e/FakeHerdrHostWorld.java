package dev.jagt.orchestrator.e2e;

import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.adapter.herdr.HerdrApi;
import dev.jagt.orchestrator.adapter.herdr.HerdrHome;
import dev.jagt.orchestrator.adapter.herdr.HerdrListing;
import dev.jagt.orchestrator.adapter.herdr.HerdrProperties;
import dev.jagt.orchestrator.adapter.herdr.HerdrReads;
import dev.jagt.orchestrator.adapter.herdr.UnixHerdrWire;
import dev.jagt.orchestrator.adapter.herdr.host.HerdrPanes;
import dev.jagt.orchestrator.adapter.herdr.host.HerdrSessionHost;
import dev.jagt.orchestrator.adapter.herdr.host.HerdrViewer;
import dev.jagt.orchestrator.adapter.herdr.host.HerdrWindows;
import dev.jagt.orchestrator.adapter.host.SystemHost;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.SessionHost;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import java.nio.file.Path;
import java.time.Clock;
import lombok.Getter;

@Getter
public final class FakeHerdrHostWorld {

  private final SessionHost host;

  FakeHerdrHostWorld(Path root, Processes processes, AgentLaunch agentRuntime) {
    HerdrHome home = new HerdrHome(new SystemHost(), new HerdrProperties("herdr", ""));
    HerdrApi api = new HerdrApi(home, processes, new UnixHerdrWire());
    HerdrReads reads = new HerdrReads(api, new HerdrListing(api), mock(Clock.class));
    HerdrPanes panes = new HerdrPanes(api, reads);
    HerdrWindows windows =
        new HerdrWindows(
            api,
            new HerdrListing(api),
            reads,
            panes,
            new HerdrViewer(home, processes, mock(TerminalDriver.class)));
    host =
        new HerdrSessionHost(
            windows,
            reads,
            panes,
            new FakeSessionEnvironmentWorld(root).getEnvironment(),
            agentRuntime);
  }
}
