package dev.jagt.orchestrator.service.launch;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.launch.routing.RoutingMemory;
import dev.jagt.orchestrator.service.task.FinishedTasks;
import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectRoutingStaleRuleTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final Assistants assistants = mock(Assistants.class, RETURNS_DEEP_STUBS);
  private final FinishedTasks finished = mock(FinishedTasks.class);
  @TempDir private Path root;
  private RoutingMemory memory;
  private ProjectRouting routing;
  private FinishedTask importByRouter;
  private FinishedTask importByHuman;
  private FinishedTask otherByRouter;

  @BeforeEach
  void setUp() {
    memory =
        new RoutingMemory(orchestratorPaths().withRoot(root).build().layout(), new FakeClock());
    routing = new ProjectRouting(configService, assistants, finished, memory);
    importByRouter =
        FinishedTask.of(
            "ABC-42",
            TaskStateBuilder.of("web", "/wt", TaskStatus.DONE)
                .standing(sb ->
                    sb.history(List.of(new StatusChange(TaskStatus.NEW, 1L, ActionOrigin.TRACKER))))
                .ticket(tb -> tb.title("Quote import"))
                .build(),
            2L);
    importByHuman =
        FinishedTask.of(
            "ABC-42",
            TaskStateBuilder.of("web", "/wt", TaskStatus.DONE)
                .standing(sb ->
                    sb.history(List.of(new StatusChange(TaskStatus.NEW, 1L, ActionOrigin.BOARD))))
                .ticket(tb -> tb.title("Quote import"))
                .build(),
            2L);
    otherByRouter =
        FinishedTask.of(
            "ABC-7",
            TaskStateBuilder.of("web", "/wt", TaskStatus.DONE)
                .standing(sb ->
                    sb.history(List.of(new StatusChange(TaskStatus.NEW, 1L, ActionOrigin.TRACKER))))
                .ticket(tb -> tb.title("Other"))
                .build(),
            2L);
    when(finished.all()).thenReturn(List.of());
  }

  @Test
  void retiresTheRuleHumanHasJustContradicted() {
    memory.remember("ABC items about quote import", "web");
    when(finished.all()).thenReturn(List.of(importByRouter));
    when(assistants
            .routing()
            .staleRule(
                eq("ABC-42"), eq(List.of("ABC items about quote import -> web")), anyString()))
        .thenReturn(
            new Answer<>(Optional.of("ABC items about quote import -> web"), TokenUsage.NONE));

    routing.placedByHand("ABC-42", "api");

    assertThat(memory.rules()).isEmpty();
  }

  @Test
  void asksNothingWhereTheRouterHadNeverPlacedThatItemItself() {
    memory.remember("ABC items about quote import", "web");
    when(finished.all()).thenReturn(List.of(importByHuman));

    routing.placedByHand("ABC-42", "api");

    verify(assistants.routing(), never()).staleRule(anyString(), any(), anyString());
    assertThat(memory.rules()).containsExactly("ABC items about quote import -> web");
  }

  @Test
  void asksNothingWhereOnlyAnotherItemWasPlacedByTheRouter() {
    memory.remember("ABC items about quote import", "web");
    when(finished.all()).thenReturn(List.of(importByHuman, otherByRouter));

    routing.placedByHand("ABC-42", "api");

    verify(assistants.routing(), never()).staleRule(anyString(), any(), anyString());
  }
}
