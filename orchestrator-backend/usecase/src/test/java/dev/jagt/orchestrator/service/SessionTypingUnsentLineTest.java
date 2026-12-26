package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SessionTypingUnsentLineTest {

  @TempDir private Path root;

  private SessionTyping typing;
  private final SessionHostModel host = SessionHostModel.claude();

  @BeforeEach
  void wiresTypingOverAnEmptyState() throws Exception {
    StateService state = stateService().withRoot(root).build();
    var wired = sessionWorld().withRoot(root).build(state, host);
    typing = wired.typing();
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    host.agentRunning("jagt", "ABC-1");
    when(host.input().nudgeTaskWindow("jagt", "ABC-1", "use the cache")).thenReturn(true);
    when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(new Reading.Read<>("> use the cache"));
    when(host.roles().screen().draft("> use the cache")).thenReturn(Optional.of("use the cache"));
  }

  @Test
  void refusesLineTheWindowTookButClosedBeforeItLeftTheInput() {
    when(host.input().submitTaskWindow("jagt", "ABC-1")).thenReturn(false);

    assertThatThrownBy(() -> typing.say("ABC-1", "use the cache"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("its window closed before the line left its input");
  }

  @Test
  void refusesLineThatStaysUnsentAfterEnterWasPressedFourTimes() {
    when(host.input().submitTaskWindow("jagt", "ABC-1")).thenReturn(true);

    assertThatThrownBy(() -> typing.say("ABC-1", "use the cache"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining(
            "still sat unsent in the agent's input after Enter was pressed 4 times");
    verify(host.input(), org.mockito.Mockito.times(3)).submitTaskWindow("jagt", "ABC-1");
  }
}
