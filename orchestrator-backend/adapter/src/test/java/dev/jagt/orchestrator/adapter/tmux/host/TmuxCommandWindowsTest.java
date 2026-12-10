package dev.jagt.orchestrator.adapter.tmux.host;

import static dev.jagt.orchestrator.adapter.tmux.host.TestTmuxSessionsBuilder.tmuxSessions;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.adapter.tmux.TmuxProperties;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.service.StateService;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class TmuxCommandWindowsTest {

  private final TerminalDriver terminal = mock(TerminalDriver.class);
  private final StateService state = mock(StateService.class);
  private final FakeProcesses processes =
      new FakeProcesses().answering(new Processes.Result(0, "@9", ""));
  private final TmuxSessions sessions = tmuxSessions().build(state, processes, terminal);
  private final TmuxCommandWindows commands =
      new TmuxCommandWindows(sessions, new TmuxOpening(sessions));

  @Test
  void scopesTheWindowBarAndTitleOptionsToTheTasksSessionAlone() {
    FakeProcesses processes = new FakeProcesses().answering(new Processes.Result(0, "", ""));
    TmuxProperties properties = new TmuxProperties("tmux", "");
    TmuxSessions sessions = tmuxSessions().withTmux(properties).build(state, processes, terminal);
    TmuxCommandWindows commands = new TmuxCommandWindows(sessions, new TmuxOpening(sessions));

    commands.openCommandWindow("jagt", "jagt", "login", List.of("no-such-cli"));

    List<List<String>> issued = processes.issued();
    assertThat(issued)
        .filteredOn(command -> command.contains("set-titles"))
        .singleElement()
        .satisfies(options ->
            assertThat(options)
                .containsSequence("set-option", "-t", "jagt", "set-titles", "on")
                .containsSequence(
                    "set-option", "-t", "jagt", "status-style", "bg=colour252,fg=colour235")
                .containsSequence("set-hook", "-t", "jagt", "after-new-window")
                .doesNotContainSequence("-g", "set-titles")
                .doesNotContain("window-status-format"));
  }

  @Test
  void runsCommandAsTheProcessOfWindowOfItsOwnQuotedWordByWord() {
    commands.openCommandWindow("jagt", "jagt", "login", List.of("no-such-cli", "auth", "it's"));

    List<List<String>> issued = processes.issued();
    assertThat(issued)
        .anySatisfy(command -> {
          assertThat(command).containsSequence("new-window", "-d", "-P");
          assertThat(command.getLast()).startsWith("'no-such-cli' 'auth' 'it'\\''s';");
        });
  }

  @Test
  void runsShellLineInTheFolderGivenAsTheProcessOfWindowOfItsOwn() {
    commands.openShellWindow("jagt", "jagt", "acceptance-alpha", Path.of("/ws"), "agent 'p'");

    List<List<String>> issued = processes.issued();
    assertThat(issued)
        .anySatisfy(command -> {
          assertThat(command).containsSequence("new-window", "-d", "-P");
          assertThat(command).containsSequence("-n", "acceptance-alpha", "-c", "/ws");
          assertThat(command.getLast()).startsWith("agent 'p';");
        });
  }

  @Test
  void opensShellWindowWithoutSelectingItWhereTheHumanWorksInAnother() {
    commands.openShellWindow("jagt", "jagt", "acceptance-alpha", Path.of("/ws"), "agent 'p'");

    assertThat(processes.issuedContaining("select-window")).isEmpty();
  }

  @Test
  void opensCommandWindowWithoutSelectingItWhereTheHumanWorksInAnother() {
    commands.openCommandWindow("jagt", "jagt", "login", List.of("no-such-cli"));

    assertThat(processes.issuedContaining("select-window")).isEmpty();
  }

  @Test
  void createsTheSessionAndShowsItToTheHumanForCommandWindow() {
    FakeProcesses processes = new FakeProcesses().answering(new Processes.Result(0, "@9", ""));
    processes.answering(new Processes.Result(1, "", "no session"), "has-session");
    processes.answering(new Processes.Result(0, "", ""), "list-clients");
    TmuxProperties properties = new TmuxProperties("/opt/jagt/tmux", "");
    TmuxSessions sessions = tmuxSessions().withTmux(properties).build(state, processes, terminal);
    TmuxCommandWindows commands = new TmuxCommandWindows(sessions, new TmuxOpening(sessions));

    commands.openCommandWindow("jagt", "jagt-title", "login", List.of("no-such-cli"));

    List<List<String>> issued = processes.issued();
    assertThat(issued)
        .anySatisfy(
            command -> assertThat(command).containsSequence("new-session", "-d", "-s", "jagt"));
    verify(terminal)
        .openViewer(eq(List.of("/opt/jagt/tmux", "attach", "-t", "jagt")), eq("jagt-title"), any());
  }
}
