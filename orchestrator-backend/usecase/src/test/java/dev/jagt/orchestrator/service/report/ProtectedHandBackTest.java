package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OwedStops;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.worktree.change.KeptPaths;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProtectedHandBackTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final WorktreeDiffs changes = mock(WorktreeDiffs.class);
  private final TaskState task =
      TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();

  @TempDir private Path root;

  private StateService state;
  private ProtectedHandBack handBack;

  @BeforeEach
  void aTaskOfAProjectProtectingItsCiFolder() {
    state = stateService().withRoot(root).build();
    state.putTask("ABC-42", task);
    handBack =
        new ProtectedHandBack(
            new KeptPaths(configService, changes), new OwedStops(state, new FakeClock()));
    when(configService.project("demo"))
        .thenReturn(
            new ProjectConfig(
                new ProjectConfig.Repository(
                    "/repo", List.of(), null, List.of(), List.of("ci/**"), null, null, null),
                new ProjectConfig.Branches("origin/main", "dev", null),
                ProjectConfig.CodeHost.defaults(),
                new ProjectConfig.Verify(List.of(), null, List.of()),
                ProjectConfig.Setup.NONE));
  }

  @Test
  void owesAStopNamingTheProtectedPathTheHandBackChanged() {
    when(changes.paths(task))
        .thenReturn(Optional.of(Map.of("demo", List.of("README.md", "ci/lint.yml"))));

    handBack.stopIfChanged("ABC-42", task);

    assertThat(state.task("ABC-42").orElseThrow().standing().owedStops())
        .extracting(TaskStop::trigger, TaskStop::evidence)
        .containsExactly(tuple(TaskStop.Trigger.PROTECTED_PATH, "demo/ci/lint.yml"));
  }

  @Test
  void owesNothingWhereTheHandBackChangedNoProtectedPath() {
    when(changes.paths(task)).thenReturn(Optional.of(Map.of("demo", List.of("src/Foo.java"))));

    handBack.stopIfChanged("ABC-42", task);

    assertThat(state.task("ABC-42").orElseThrow().standing().owedStops()).isEmpty();
  }

  @Test
  void owesAStopNamingUnreadWhereTheChangedPathsCannotBeRead() {
    when(changes.paths(task)).thenReturn(Optional.empty());

    handBack.stopIfChanged("ABC-42", task);

    assertThat(state.task("ABC-42").orElseThrow().standing().owedStops())
        .extracting(TaskStop::trigger, TaskStop::evidence)
        .containsExactly(tuple(TaskStop.Trigger.PROTECTED_PATH, KeptPaths.UNREAD));
  }

  @Test
  void owesNothingWhereTheProjectProtectsNothing() {
    when(configService.project("demo"))
        .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));

    handBack.stopIfChanged("ABC-42", task);

    assertThat(state.task("ABC-42").orElseThrow().standing().owedStops()).isEmpty();
  }
}
