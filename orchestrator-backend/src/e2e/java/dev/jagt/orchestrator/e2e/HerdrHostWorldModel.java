package dev.jagt.orchestrator.e2e;

import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.adapter.herdr.HerdrApi;
import dev.jagt.orchestrator.adapter.herdr.HerdrHome;
import dev.jagt.orchestrator.adapter.herdr.HerdrListing;
import dev.jagt.orchestrator.adapter.herdr.HerdrProperties;
import dev.jagt.orchestrator.adapter.herdr.HerdrReads;
import dev.jagt.orchestrator.adapter.herdr.UnixHerdrWire;
import dev.jagt.orchestrator.adapter.herdr.host.HerdrPanes;
import dev.jagt.orchestrator.adapter.herdr.host.HerdrProjectViews;
import dev.jagt.orchestrator.adapter.herdr.host.HerdrSessions;
import dev.jagt.orchestrator.adapter.herdr.host.HerdrTaskWindows;
import dev.jagt.orchestrator.adapter.herdr.host.HerdrViewer;
import dev.jagt.orchestrator.adapter.herdr.host.HerdrWindowScreen;
import dev.jagt.orchestrator.adapter.herdr.host.HerdrWindows;
import dev.jagt.orchestrator.adapter.host.SystemHost;
import dev.jagt.orchestrator.adapter.terminal.AgentWindowCommands;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.session.CliDrivers;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import lombok.Getter;

@Getter
public final class HerdrHostWorldModel {

  private final TaskWindows taskWindows;
  private final WindowScreen screen;

  HerdrHostWorldModel(Path root, Processes processes, AgentLaunch agentRuntime) {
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
    HerdrSessions sessions =
        new HerdrSessions(
            windows, reads, new SessionEnvironmentWorldModel(root).getEnvironment(), _ -> {});
    taskWindows =
        new HerdrTaskWindows(
            sessions,
            new AgentWindowCommands(agentRuntime, new CliDrivers(List.of())),
            new HerdrProjectViews(api, sessions, panes));
    screen = new HerdrWindowScreen(sessions, panes, api);
  }
}
