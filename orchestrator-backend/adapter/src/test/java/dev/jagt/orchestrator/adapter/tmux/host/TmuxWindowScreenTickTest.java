package dev.jagt.orchestrator.adapter.tmux.host;

import static dev.jagt.orchestrator.adapter.tmux.host.TestTmuxSessionsBuilder.tmuxSessions;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.adapter.tmux.TmuxProperties;
import dev.jagt.orchestrator.adapter.tmux.TmuxReads;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowScreen.WindowState;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class TmuxWindowScreenTickTest {

  private final TerminalDriver terminal = mock(TerminalDriver.class);
  private final StateService state = mock(StateService.class);

  @Test
  void listsWindowsOnceAndReadsTheProcessTableOnceForEveryTaskOfTick() {
    FakeProcesses processes = new FakeProcesses();
    processes.answering(
        new Processes.Result(
            0,
            """
            jagt\t@1 100 1700000000 ABC-1
            jagt\t@2 200 1700000001 ABC-2
            jagt\t@3 300 1700000002 ABC-3
            """,
            ""),
        "list-windows",
        "-a");
    processes.answering(new Processes.Result(0, "    1\n  100\n  300\n", ""), "ps");
    TmuxReads reads = new TmuxReads(processes, new TmuxProperties("", ""));
    TmuxWindowScreen screen =
        new TmuxWindowScreen(tmuxSessions().build(state, processes, reads, terminal));
    List<Reading<WindowState>> states = new java.util.ArrayList<>();

    reads.once(() -> {
      states.add(screen.taskWindowState("jagt", "ABC-1"));
      states.add(screen.taskWindowState("jagt", "ABC-2"));
      states.add(screen.taskWindowState("jagt", "ABC-3"));
    });

    assertThat(states)
        .containsExactly(
            new Reading.Read<>(WindowState.AGENT_RUNNING),
            new Reading.Read<>(WindowState.DEAD_SHELL),
            new Reading.Read<>(WindowState.AGENT_RUNNING));
    assertThat(processes.issuedContaining("list-windows")).hasSize(1);
    assertThat(processes.issuedContaining("ps")).hasSize(1);
    assertThat(processes.issuedContaining("pgrep")).isEmpty();
  }

  @ParameterizedTest
  @MethodSource("windowChanges")
  void listsWindowsAgainWhenWindowIsChangedWithinTheTick(Consumer<TmuxSessions> change) {
    FakeProcesses processes = new FakeProcesses().answering(new Processes.Result(0, "", ""));
    processes.answering(
        new Processes.Result(0, "jagt\t@1 100 1700000000 ABC-1\n", ""), "list-windows");
    TmuxReads reads = new TmuxReads(processes, new TmuxProperties("", ""));
    TmuxSessions sessions = tmuxSessions().build(state, processes, reads, terminal);
    TmuxWindowScreen screen = new TmuxWindowScreen(sessions);

    reads.once(() -> {
      screen.lastWindowActivityMillis("jagt", "ABC-1");
      change.accept(sessions);
      screen.lastWindowActivityMillis("jagt", "ABC-1");
    });

    assertThat(processes.issuedContaining("list-windows", "-a")).hasSize(2);
  }

  private static Stream<Consumer<TmuxSessions>> windowChanges() {
    return Stream.of(
        sessions -> new TmuxWindowInput(sessions).submitTaskWindow("jagt", "ABC-1"),
        sessions ->
            new TmuxCommandWindows(sessions, new TmuxOpening(sessions))
                .openCommandWindow("jagt", "jagt", "login", List.of("no-such-cli")),
        sessions ->
            tmuxSessions()
                .taskWindows(sessions, mock(AgentLaunch.class))
                .killTaskWindows("jagt", "ABC-1"),
        sessions ->
            new TmuxWindowInput(sessions).pressTaskWindow("jagt", "ABC-1", WindowInput.Key.DOWN));
  }

  @Test
  void readsOnlyTheWindowsOfTheSessionAskedAboutWithinTick() {
    FakeProcesses processes = new FakeProcesses();
    processes.answering(
        new Processes.Result(0, "other\t@4 400 1700000009 ABC-4\n", ""), "list-windows");
    TmuxReads reads = new TmuxReads(processes, new TmuxProperties("", ""));
    TmuxWindowScreen screen =
        new TmuxWindowScreen(tmuxSessions().build(state, processes, reads, terminal));
    List<Reading<Long>> activity = new java.util.ArrayList<>();

    reads.once(() -> activity.add(screen.lastWindowActivityMillis("jagt", "ABC-4")));

    assertThat(activity).containsExactly(new Reading.Gone<>());
  }

  @Test
  void listsWindowsAgainForReadAfterTheTickEnded() {
    FakeProcesses processes = new FakeProcesses();
    processes.answering(
        new Processes.Result(0, "jagt\t@1 100 1700000000 ABC-1\n", ""), "list-windows");
    TmuxReads reads = new TmuxReads(processes, new TmuxProperties("", ""));
    TmuxWindowScreen screen =
        new TmuxWindowScreen(tmuxSessions().build(state, processes, reads, terminal));

    reads.once(() -> screen.lastWindowActivityMillis("jagt", "ABC-1"));
    screen.lastWindowActivityMillis("jagt", "ABC-1");

    assertThat(processes.issuedContaining("list-windows")).hasSize(2);
  }
}
