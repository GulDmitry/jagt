package dev.jagt.orchestrator.adapter.tmux.host;

import static dev.jagt.orchestrator.adapter.tmux.host.TestTmuxSessionsBuilder.tmuxSessions;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("scenario:session-host/a-long-command")
class TmuxWindowScreenCommandTest {

  private final TerminalDriver terminal = mock(TerminalDriver.class);
  private final StateService state = mock(StateService.class);

  @Test
  void namesTheCommandRunningUnderThePaneOfTheTasksWindow() throws Exception {
    Process pane = new ProcessBuilder("sh", "-c", "sleep 30; echo done").start();
    try {
      await().until(() -> pane.descendants().findAny().isPresent());
      FakeProcesses processes = new FakeProcesses();
      processes.answering(
          new Processes.Result(0, "@1 " + pane.pid() + " 1700000000 ABC-1\n", ""), "list-windows");
      TmuxWindowScreen screen =
          new TmuxWindowScreen(tmuxSessions().build(state, processes, terminal));

      Reading<Session.Command> command = screen.agentCommand("jagt", "ABC-1", 1);

      assertThat(command)
          .isInstanceOfSatisfying(
              Reading.Read.class,
              read -> assertThat(((Session.Command) read.value()).executable()).isEqualTo("sleep"));
    } finally {
      List<ProcessHandle> kids = pane.descendants().toList();
      pane.destroyForcibly();
      kids.forEach(ProcessHandle::destroyForcibly);
      pane.waitFor();
      kids.forEach(kid -> kid.onExit().join());
    }
  }

  @Test
  void readsNoCommandWhereTheSessionHoldsNoWindowOfTheTask() {
    FakeProcesses processes = new FakeProcesses();
    processes.answering(new Processes.Result(0, "@1 100 1700000000 XABC-1\n", ""), "list-windows");
    TmuxWindowScreen screen =
        new TmuxWindowScreen(tmuxSessions().build(state, processes, terminal));

    assertThat(screen.agentCommand("jagt", "ABC-1", 1)).isEqualTo(new Reading.Gone<>());
  }
}
