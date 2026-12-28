package dev.jagt.orchestrator.adapter.herdr.host;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.adapter.herdr.FakeHerdrWire;
import dev.jagt.orchestrator.adapter.herdr.HerdrApi;
import dev.jagt.orchestrator.adapter.herdr.HerdrHome;
import dev.jagt.orchestrator.adapter.herdr.HerdrListing;
import dev.jagt.orchestrator.adapter.herdr.HerdrProperties;
import dev.jagt.orchestrator.adapter.herdr.HerdrReads;
import dev.jagt.orchestrator.adapter.terminal.AgentWindowCommands;
import dev.jagt.orchestrator.adapter.terminal.SessionEnvironment;
import dev.jagt.orchestrator.adapter.worktree.NoWorktreeContainers;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.session.CliDrivers;
import dev.jagt.orchestrator.testing.FakeHost;
import java.io.IOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;

/** The herdr window roles over a fake herdr server, and the doubles around it. */
@Getter
final class HerdrWorldModel {

  private final TerminalDriver terminal = mock(TerminalDriver.class);
  private final Clock clock = mock(Clock.class);
  private final List<Object> published = new ArrayList<>();
  private final FakeProcesses processes =
      new FakeProcesses().answering(new Processes.Result(0, "", ""));
  private final FakeHerdrWire herdr;
  private final HerdrReads reads;
  private final HerdrTaskWindows taskWindows;
  private final HerdrCommandWindows commandWindows;
  private final HerdrWindowInput input;
  private final HerdrWindowScreen screen;

  void opensTaskWindow(String task) {
    taskWindows.openTaskWindow(
        "jagt", "agents", task, null, java.nio.file.Path.of("/tmp"), LaunchMode.WORK, Rung.none());
  }

  void opensGroupedTab(String task, String project) {
    opensTaskWindow(task);
    taskWindows.groupTaskWindow("jagt", task, project);
  }

  void listsWindowsAroundNudge() {
    reads.once(() -> {
      reads.windows("jagt");
      input.nudgeTaskWindow("jagt", "ABC-1", "continue");
      reads.windows("jagt");
    });
  }

  HerdrWorldModel() throws IOException {
    AgentLaunch agent = mock(AgentLaunch.class);
    herdr = new FakeHerdrWire();
    HerdrApi api =
        new HerdrApi(
            new HerdrHome(FakeHost.machine(), new HerdrProperties("/bin/herdr", "/state/herdr")),
            processes,
            herdr);
    reads = new HerdrReads(api, new HerdrListing(api), clock);
    HerdrPanes panes = new HerdrPanes(api, reads);
    HerdrSessions sessions =
        new HerdrSessions(
            new HerdrWindows(
                api,
                new HerdrListing(api),
                reads,
                panes,
                new HerdrViewer(
                    new HerdrHome(
                        FakeHost.machine(), new HerdrProperties("/bin/herdr", "/state/herdr")),
                    processes,
                    terminal)),
            reads,
            new SessionEnvironment(
                new OrchestratorPaths(OrchestratorProperties.defaults(), FakeHost.machine()),
                new NoWorktreeContainers(),
                FakeHost.machine(),
                mock(StateService.class)),
            published::add);
    taskWindows =
        new HerdrTaskWindows(
            sessions,
            new AgentWindowCommands(agent, new CliDrivers(List.of())),
            new HerdrProjectViews(api, sessions, panes));
    commandWindows = new HerdrCommandWindows(sessions);
    input = new HerdrWindowInput(sessions, panes, new HerdrNudges(api, reads));
    screen = new HerdrWindowScreen(sessions, panes, api);
    when(agent.sessionCommand(any(), eq(LaunchMode.WORK), eq(Rung.none())))
        .thenReturn("agent --go");
    when(agent.reviveCommand(any())).thenReturn("agent --continue");
  }
}
