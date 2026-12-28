package dev.jagt.orchestrator.surface.board.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.SessionTyping;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TypedLineControllerTest {

  private final SessionTyping typing = mock(SessionTyping.class);
  private final CommandService commands = mock(CommandService.class);
  private final TaskRefs refs = mock(TaskRefs.class);
  private final TypedLineController api = new TypedLineController(typing, commands, refs);

  @Test
  void saysLineToTheSessionOfTheTaskTheReportIsAbout() {
    when(typing.say("a1", "no, answer 2 differently")).thenReturn("Said to the agent.");

    assertThat(
            api.say("a1", new TypedLineController.LineRequest("no, answer 2 differently"))
                .message())
        .isEqualTo("Said to the agent.");
  }

  @Test
  void refusesAnEmptyLineRatherThanInterruptingSessionWithNothing() {
    assertThatThrownBy(() -> api.say("a1", new TypedLineController.LineRequest("   ")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("nothing to say");
    verifyNoInteractions(typing);
  }

  @Test
  void runsTheLineThroughTheRunVerbsGate() {
    when(commands.executeLine("a1", TaskAction.RUN, "ls -la"))
        .thenReturn("Run in the agent's window.");

    assertThat(api.run("a1", new TypedLineController.LineRequest(" ls -la ")).message())
        .isEqualTo("Run in the agent's window.");
  }

  @Test
  void refusesAnEmptyRunRatherThanTypingTheEscapeAlone() {
    assertThatThrownBy(() -> api.run("a1", new TypedLineController.LineRequest("  ")))
        .isInstanceOf(IllegalArgumentException.class);
    verifyNoInteractions(commands);
  }

  @Test
  void pressesTheNamedKeyInTheSessionOfTheTask() {
    when(typing.press("a1", WindowInput.Key.CTRL_C)).thenReturn("Pressed CTRL_C.");

    assertThat(api.key("a1", new TypedLineController.KeyRequest("CTRL_C")).message())
        .isEqualTo("Pressed CTRL_C.");
  }

  @ParameterizedTest
  @ValueSource(strings = {"ctrl-c", "Escape", "C-c; rm", ""})
  void refusesKeyOutsideTheFixedSet(String name) {
    assertThatThrownBy(() -> api.key("a1", new TypedLineController.KeyRequest(name)))
        .isInstanceOf(IllegalArgumentException.class);
    verifyNoInteractions(typing);
  }

  @Test
  void namesTheTaskWhenLineIsSaid() {
    when(typing.say("p3", "yes")).thenReturn("Said to the agent.");
    when(refs.of("p3")).thenReturn(new TaskRefs.Ref("ABC-42", "p3"));

    assertThat(api.say("p3", new TypedLineController.LineRequest("yes")).about())
        .isEqualTo(new TaskRefs.Ref("ABC-42", "p3"));
  }

  @Test
  void namesTheTaskWhenLineIsRun() {
    when(commands.executeLine("p3", TaskAction.RUN, "ls")).thenReturn("Run in the agent's window.");
    when(refs.of("p3")).thenReturn(new TaskRefs.Ref("ABC-42", "p3"));

    assertThat(api.run("p3", new TypedLineController.LineRequest("ls")).about())
        .isEqualTo(new TaskRefs.Ref("ABC-42", "p3"));
  }

  @Test
  void namesTheTaskWhenKeyIsPressed() {
    when(typing.press("p3", WindowInput.Key.CTRL_C)).thenReturn("Pressed CTRL_C.");
    when(refs.of("p3")).thenReturn(new TaskRefs.Ref("ABC-42", "p3"));

    assertThat(api.key("p3", new TypedLineController.KeyRequest("CTRL_C")).about())
        .isEqualTo(new TaskRefs.Ref("ABC-42", "p3"));
  }
}
