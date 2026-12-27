package dev.jagt.orchestrator.adapter.tmux.host;

import static dev.jagt.orchestrator.adapter.tmux.host.TestTmuxSessionsBuilder.tmuxSessions;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TmuxWindowScreenUnreadableTest {

  private final TerminalDriver terminal = mock(TerminalDriver.class);
  private final StateService state = mock(StateService.class);

  @Test
  @Tag("scenario:session-stream/a-window-cannot-be-read")
  void answersUnreadableRatherThanGoneWhenTheWindowIsThereButItsScreenCannotBeRead() {
    FakeProcesses processes = new FakeProcesses();
    processes.answering(new Processes.Result(0, "@1 100 1700000000 ABC-1\n", ""), "list-windows");
    processes.answering(new Processes.Result(1, "", "can't find pane"), "capture-pane");
    TmuxWindowScreen screen =
        new TmuxWindowScreen(tmuxSessions().build(state, processes, terminal));

    assertThat(screen.screenOf("jagt", "ABC-1"))
        .isEqualTo(
            new Reading.Unreadable<>(
                Observation.Cause.FAILED, "tmux capture-pane @1 failed (exit 1): can't find pane"));
  }

  @Test
  @Tag("scenario:runtime/the-windows-cannot-be-listed")
  void answersUnreadableForTheWindowStateWhereTmuxCannotListTheWindows() {
    FakeProcesses processes = new FakeProcesses();
    processes.answering(new Processes.Result(1, "", "server exited unexpectedly"), "list-windows");
    TmuxWindowScreen screen =
        new TmuxWindowScreen(tmuxSessions().build(state, processes, terminal));

    assertThat(screen.taskWindowState("jagt", "ABC-1"))
        .isEqualTo(
            new Reading.Unreadable<>(
                Observation.Cause.FAILED,
                "tmux list-windows jagt failed (exit 1): server exited unexpectedly"));
  }

  @Test
  @Tag("scenario:runtime/the-windows-cannot-be-listed")
  void answersUnreadableForTheLastActivityWhereTmuxCannotListTheWindows() {
    FakeProcesses processes = new FakeProcesses();
    processes.answering(new Processes.Result(1, "", "server exited unexpectedly"), "list-windows");
    TmuxWindowScreen screen =
        new TmuxWindowScreen(tmuxSessions().build(state, processes, terminal));

    assertThat(screen.lastWindowActivityMillis("jagt", "ABC-1"))
        .isEqualTo(
            new Reading.Unreadable<>(
                Observation.Cause.FAILED,
                "tmux list-windows jagt failed (exit 1): server exited unexpectedly"));
  }

  @Test
  @Tag("scenario:session-stream/a-window-cannot-be-read")
  void answersUnreadableForTheExitTailWhenTheStoppedWindowCannotBeCaptured() {
    FakeProcesses processes = new FakeProcesses();
    processes.answering(new Processes.Result(0, "@1 100 1700000000 ABC-1\n", ""), "list-windows");
    processes.answering(new Processes.Result(1, "", ""), "pgrep");
    processes.answering(new Processes.Result(1, "", "can't find pane"), "capture-pane");
    TmuxWindowScreen screen =
        new TmuxWindowScreen(tmuxSessions().build(state, processes, terminal));

    assertThat(screen.exitTail("jagt", "ABC-1"))
        .isEqualTo(
            new Reading.Unreadable<>(
                Observation.Cause.FAILED, "tmux capture-pane @1 failed (exit 1): can't find pane"));
  }
}
