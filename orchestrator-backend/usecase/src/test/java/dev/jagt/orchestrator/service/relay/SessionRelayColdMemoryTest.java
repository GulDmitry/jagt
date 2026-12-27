package dev.jagt.orchestrator.service.relay;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.service.FreshReason;
import dev.jagt.orchestrator.service.SessionHostModel;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SessionRelayColdMemoryTest {

  private static final long MEGABYTE = 1024L * 1024L;

  @TempDir private Path root;

  private final SessionHostModel host = SessionHostModel.claude();

  @Test
  @Tag("scenario:server-environment/a-start-waits-for-memory")
  void coldPromptStartsNothingWhereTheMemoryHasNoRoomForAnotherSession() throws Exception {
    StateService state = stateService().withRoot(root).build();
    SessionRelay relay =
        sessionWorld()
            .withRoot(root)
            .withMachine(FakeHost.machine().withMemory(4096 * MEGABYTE, 4096 * MEGABYTE))
            .withYaml(
                """
                orchestrator:
                  projects: {}
                  sessionMemoryMegabytes: 2048
                  agent:
                    submitWait: 0
                    draftPoll: 20ms
                """)
            .build(state, host)
            .relay();
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());

    boolean started =
        relay.relayUnderCold("ABC-1", "and handle empty files", FreshReason.COLD_PROMPT);

    assertThat(started).isFalse();
    verify(host.tasks(), never())
        .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), any());
  }
}
