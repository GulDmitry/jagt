package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestAgentWindowsBuilder.agentWindows;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PartRun;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgentWindowsKillTest {

  @TempDir private Path root;

  private final SessionHostModel host = SessionHostModel.claude();
  private StateService state;
  private AgentWindows windows;

  @BeforeEach
  void wiresTheWindowsOverAnEmptyState() throws IOException {
    state = stateService().withRoot(root).build();
    windows = agentWindows().overRoot(host, root, state);
  }

  @Test
  void countsTheWindowsOfTheTaskAndOfEachOfItsPartsKilled() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("alpha", root.toString(), TaskStatus.IN_PROGRESS)
            .build()
            .withGate(g ->
                g.withParts(
                    List.of(
                        PartRun.declared("p1", "alpha", "the endpoint", List.of()),
                        PartRun.declared("p2", "alpha", "the page", List.of())))));
    when(host.tasks().killTaskWindows(anyString(), anyString())).thenReturn(2);
    when(host.tasks().killTaskWindows(anyString(), eq("ABC-1"))).thenReturn(1);

    int killed = windows.kill("ABC-1");

    assertThat(killed).isEqualTo(5);
  }

  @Test
  void countsOnlyTheWindowOfTheTaskWhereTheStateNoLongerHoldsIt() {
    when(host.tasks().killTaskWindows(anyString(), eq("ABC-9"))).thenReturn(1);

    int killed = windows.kill("ABC-9");

    assertThat(killed).isEqualTo(1);
  }

  @Test
  void answersTheViewerSessionItFocusedTheTaskWindowIn() {
    String viewer = windows.focus("jagt", "ABC-1");

    assertThat(viewer).isEqualTo("jagt");
  }
}
