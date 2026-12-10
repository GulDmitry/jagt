package dev.jagt.orchestrator.adapter.tmux.host;

import static dev.jagt.orchestrator.adapter.tmux.host.TestTmuxSessionsBuilder.tmuxSessions;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.service.StateService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TmuxWindowInputTest {

  private final TerminalDriver terminal = mock(TerminalDriver.class);
  private final StateService state = mock(StateService.class);

  @Test
  void typesTheNudgeLiterallyThenPressesEnterInTheTasksWindow() {
    FakeProcesses processes = new FakeProcesses().answering(new Processes.Result(0, "", ""));
    processes.answering(new Processes.Result(0, "@2 200 1700000500 ABC-1\n", ""), "list-windows");
    TmuxWindowInput input = new TmuxWindowInput(tmuxSessions().build(state, processes, terminal));

    boolean nudged = input.nudgeTaskWindow("jagt", "ABC-1", "carry on");

    assertThat(nudged).isTrue();
    List<List<String>> commands = processes.issued();
    assertThat(commands)
        .anySatisfy(command ->
            assertThat(command).containsSequence("send-keys", "-t", "@2", "-l", "carry on"));
    assertThat(commands)
        .anySatisfy(
            command -> assertThat(command).containsSequence("send-keys", "-t", "@2", "Enter"));
  }

  @Test
  void nudgesNoWindowTheTaskDoesNotHave() {
    FakeProcesses processes =
        new FakeProcesses()
            .answering(new Processes.Result(1, "", "no server running on /tmp/tmux-501/default"));
    TmuxWindowInput input = new TmuxWindowInput(tmuxSessions().build(state, processes, terminal));

    assertThat(input.nudgeTaskWindow("jagt", "ABC-1", "carry on")).isFalse();
  }

  @Test
  void submitsWhatTheInputHoldsByPressingEnterInTheTasksWindow() {
    FakeProcesses processes = new FakeProcesses().answering(new Processes.Result(0, "", ""));
    processes.answering(new Processes.Result(0, "@2 200 1700000500 ABC-1\n", ""), "list-windows");
    TmuxWindowInput input = new TmuxWindowInput(tmuxSessions().build(state, processes, terminal));

    boolean submitted = input.submitTaskWindow("jagt", "ABC-1");

    assertThat(submitted).isTrue();
    List<List<String>> commands = processes.issued();
    assertThat(commands)
        .anySatisfy(
            command -> assertThat(command).containsSequence("send-keys", "-t", "@2", "Enter"));
  }

  @Test
  void submitsNothingWhereTheTaskHasNoWindow() {
    FakeProcesses processes =
        new FakeProcesses()
            .answering(new Processes.Result(1, "", "no server running on /tmp/tmux-501/default"));
    TmuxWindowInput input = new TmuxWindowInput(tmuxSessions().build(state, processes, terminal));

    assertThat(input.submitTaskWindow("jagt", "ABC-1")).isFalse();
  }

  @ParameterizedTest
  @CsvSource({
    "ESCAPE,Escape",
    "UP,Up",
    "DOWN,Down",
    "LEFT,Left",
    "RIGHT,Right",
    "TAB,Tab",
    "SPACE,Space",
    "ENTER,Enter",
    "CTRL_C,C-c",
    "CTRL_U,C-u",
    "DIGIT_1,1",
    "DIGIT_2,2",
    "DIGIT_3,3",
    "DIGIT_4,4",
    "DIGIT_5,5",
    "DIGIT_6,6",
    "DIGIT_7,7",
    "DIGIT_8,8",
    "DIGIT_9,9"
  })
  void pressesKeyByItsNameInTheTasksWindowNeverAsLiteralText(WindowInput.Key key, String tmuxName) {
    FakeProcesses processes = new FakeProcesses().answering(new Processes.Result(0, "", ""));
    processes.answering(new Processes.Result(0, "@2 200 1700000500 ABC-1\n", ""), "list-windows");
    TmuxWindowInput input = new TmuxWindowInput(tmuxSessions().build(state, processes, terminal));

    boolean pressed = input.pressTaskWindow("jagt", "ABC-1", key);

    assertThat(pressed).isTrue();
    List<List<String>> commands = processes.issued();
    assertThat(commands)
        .anySatisfy(
            command -> assertThat(command).containsSequence("send-keys", "-t", "@2", tmuxName))
        .noneSatisfy(command -> assertThat(command).contains("-l"));
  }

  @Test
  void pressesNoKeyWhereTheTaskHasNoWindow() {
    FakeProcesses processes =
        new FakeProcesses()
            .answering(new Processes.Result(1, "", "no server running on /tmp/tmux-501/default"));
    TmuxWindowInput input = new TmuxWindowInput(tmuxSessions().build(state, processes, terminal));

    assertThat(input.pressTaskWindow("jagt", "ABC-1", WindowInput.Key.ESCAPE)).isFalse();
  }
}
