package dev.jagt.orchestrator.service.report.handback;

import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OwedStops;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.TurnMarks;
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
import org.junit.jupiter.api.Tag;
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
  void taskOfProjectProtectingItsCiFolder() {
    state = stateService().withRoot(root).build();
    state.putTask("ABC-42", task);
    handBack =
        new ProtectedHandBack(
            new KeptPaths(configService, changes),
            new OwedStops(state, new FakeClock()),
            new ProtectedChanges(new TurnMarks(state), changes));
    when(configService.project("demo"))
        .thenReturn(projectConfig().withProtectedPaths(List.of("ci/**")).build());
  }

  @Test
  void owesStopNamingTheProtectedPathTheHandBackChanged() {
    when(changes.paths(task))
        .thenReturn(Optional.of(Map.of("demo", List.of("README.md", "ci/lint.yml"))));

    handBack.stopIfChanged("ABC-42", task);

    assertThat(state.task("ABC-42").orElseThrow().standing().owedStops())
        .extracting(TaskStop::trigger, TaskStop::evidence)
        .containsExactly(tuple(TaskStop.Trigger.PROTECTED_PATH, "demo/ci/lint.yml"));
  }

  @Test
  @Tag("scenario:guards/a-protected-change-stops-the-task-once")
  void owesNoSecondStopWhereTheSameChangeIsHandedBackAgain() {
    when(changes.paths(any())).thenReturn(Optional.of(Map.of("demo", List.of("ci/lint.yml"))));
    when(changes.reviewKey(any())).thenReturn("tree-1");
    handBack.stopIfChanged("ABC-42", task);

    handBack.stopIfChanged("ABC-42", state.task("ABC-42").orElseThrow());

    assertThat(state.task("ABC-42").orElseThrow().standing().owedStops())
        .extracting(TaskStop::trigger, TaskStop::evidence)
        .containsExactly(tuple(TaskStop.Trigger.PROTECTED_PATH, "demo/ci/lint.yml"));
  }

  @Test
  @Tag("scenario:guards/a-protected-change-stops-the-task-once")
  void owesStopAgainWhereTheChangedTreeDiffersFromTheOneStoppedOn() {
    when(changes.paths(any())).thenReturn(Optional.of(Map.of("demo", List.of("ci/lint.yml"))));
    when(changes.reviewKey(any())).thenReturn("tree-1");
    handBack.stopIfChanged("ABC-42", task);
    when(changes.reviewKey(any())).thenReturn("tree-2");

    handBack.stopIfChanged("ABC-42", state.task("ABC-42").orElseThrow());

    assertThat(state.task("ABC-42").orElseThrow().standing().owedStops()).hasSize(2);
  }

  @Test
  @Tag("scenario:guards/a-protected-change-stops-the-task-once")
  void owesStopAgainWhereTheChangedPathDiffersFromTheOneStoppedOn() {
    when(changes.reviewKey(any())).thenReturn("tree-1");
    when(changes.paths(any())).thenReturn(Optional.of(Map.of("demo", List.of("ci/lint.yml"))));
    handBack.stopIfChanged("ABC-42", task);
    when(changes.paths(any())).thenReturn(Optional.of(Map.of("demo", List.of("ci/deploy.yml"))));

    handBack.stopIfChanged("ABC-42", state.task("ABC-42").orElseThrow());

    assertThat(state.task("ABC-42").orElseThrow().standing().owedStops())
        .extracting(TaskStop::evidence)
        .containsExactly("demo/ci/lint.yml", "demo/ci/deploy.yml");
  }

  @Test
  @Tag("scenario:guards/a-protected-change-stops-the-task-once")
  void owesStopEachTimeWhereTheChangedPathsCannotBeRead() {
    when(changes.paths(any())).thenReturn(Optional.empty());
    when(changes.reviewKey(any())).thenReturn("tree-1");
    handBack.stopIfChanged("ABC-42", task);

    handBack.stopIfChanged("ABC-42", state.task("ABC-42").orElseThrow());

    assertThat(state.task("ABC-42").orElseThrow().standing().owedStops()).hasSize(2);
  }

  @Test
  void owesNothingWhereTheHandBackChangedNoProtectedPath() {
    when(changes.paths(task)).thenReturn(Optional.of(Map.of("demo", List.of("src/Foo.java"))));

    handBack.stopIfChanged("ABC-42", task);

    assertThat(state.task("ABC-42").orElseThrow().standing().owedStops()).isEmpty();
  }

  @Test
  void owesStopNamingUnreadWhereTheChangedPathsCannotBeRead() {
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
