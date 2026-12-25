package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.instruction.Delivery;
import dev.jagt.orchestrator.task.instruction.Instruction;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FreshStartsInstructionsTest {

  @TempDir private Path root;

  private final SessionHostModel host = SessionHostModel.claude();

  @Test
  @Tag("scenario:instruction-ledger/a-session-takes-what-it-was-told-to-read")
  void marksTheInstructionReadOnceTheFreshSessionsWindowIsOpen() throws Exception {
    StateService state = stateService().withRoot(root).build();
    var relay = sessionWorld().withRoot(root).build(state, host).relay();
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build());
    when(host.screen().taskWindowState("jagt", "ABC-1"))
        .thenReturn(WindowScreen.WindowState.MISSING);

    relay.relayFresh("ABC-1", "Review round for http://mr/1.");

    assertThat(state.task("ABC-1").orElseThrow().instructions().entries())
        .extracting(Instruction::delivery)
        .hasSize(1)
        .allMatch(delivery -> delivery instanceof Delivery.Read);
  }
}
