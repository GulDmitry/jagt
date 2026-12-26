package dev.jagt.orchestrator.service.relay;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.AgentWindows;
import dev.jagt.orchestrator.service.SessionHostModel;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.instruction.Delivery;
import dev.jagt.orchestrator.task.instruction.Instruction;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SessionRelayInstructionsTest {

  @TempDir private Path root;

  private final SessionHostModel host = SessionHostModel.claude();
  private StateService state;
  private SessionRelay relay;

  @BeforeEach
  void putsTaskWithItsSessionRunning() throws Exception {
    state = stateService().withRoot(root).build();
    relay = sessionWorld().withRoot(root).build(state, host).relay();
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build());
    host.agentRunning("jagt", "ABC-1");
  }

  @Test
  @Tag("scenario:instruction-ledger/a-session-takes-what-it-was-told-to-read")
  void marksTheInstructionReadWhenTheRunningSessionWasNudgedToReadIt() {
    when(host.input().nudgeTaskWindow("jagt", "ABC-1", AgentWindows.NUDGE)).thenReturn(true);

    relay.relayFresh("ABC-1", "Review round for http://mr/1.");

    assertThat(state.task("ABC-1").orElseThrow().instructions().entries())
        .extracting(Instruction::delivery)
        .hasSize(1)
        .allMatch(delivery -> delivery instanceof Delivery.Read);
  }

  @Test
  @Tag("scenario:instruction-ledger/a-session-takes-what-it-was-told-to-read")
  void leavesTheInstructionWrittenWhileTheHumanTypesInTheAgentsWindow() {
    when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(new Reading.Read<>("typed"));
    when(host.roles().screen().holdsDraft("typed")).thenReturn(true);

    relay.relayFresh("ABC-1", "Review round for http://mr/1.");

    assertThat(state.task("ABC-1").orElseThrow().instructions().entries())
        .extracting(Instruction::delivery)
        .hasSize(1)
        .allMatch(delivery -> delivery instanceof Delivery.Written);
  }
}
