package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FreshStartsMemoryTest {

  private static final long MEGABYTE = 1024L * 1024L;

  @TempDir private Path root;

  private final SessionHostModel host = SessionHostModel.claude();
  private FreshStarts freshStarts;
  private TaskState task;

  @BeforeEach
  void taskInProgressOnMachineWithNoRoomForOneMoreSession() throws Exception {
    StateService state = stateService().withRoot(root).build();
    freshStarts =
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
            .freshStarts();
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    task = state.task("ABC-1").orElseThrow();
  }

  @Test
  @Tag("scenario:server-environment/a-start-waits-for-memory")
  void startsNoSessionWhereTheMemoryHasNoRoom() {
    boolean started =
        freshStarts.startFresh("ABC-1", task, FreshReason.IDLE_PAST_CACHE.cause(), null);

    assertThat(started).isFalse();
    verify(host.tasks(), never())
        .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), any());
  }

  @Test
  @Tag("scenario:server-environment/a-start-waits-for-memory")
  void tellsTheCallerTheStartWaitsWhereTheMemoryHasNoRoom() {
    FreshStarts.Start start =
        freshStarts.startWhenFree("ABC-1", task, FreshReason.IDLE_PAST_CACHE.cause());

    assertThat(start).isEqualTo(FreshStarts.Start.WAITING);
  }
}
