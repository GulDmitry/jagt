package dev.jagt.orchestrator.job.conflict;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.git.BranchPosition;
import dev.jagt.orchestrator.service.git.ChangedFiles;
import dev.jagt.orchestrator.service.git.DiffReads;
import dev.jagt.orchestrator.service.git.TreeChanges;
import dev.jagt.orchestrator.service.repo.MergedRequests;
import dev.jagt.orchestrator.service.repo.RepoDeparture;
import dev.jagt.orchestrator.service.worktree.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class MergedReadJobTest {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {});

  @Test
  void taskIsShippedAndPolledAgainWhenTheBaseWasResetUnderItsMergedRequest(@TempDir Path root) {
    StateService state =
        new StateService(
            new JsonMapper(),
            new OrchestratorPaths(
                OrchestratorProperties.defaults()
                    .withRoot(root.toString())
                    .withStateFile(root.resolve("state.json").toString()),
                FakeHost.machine()),
            REDUCER,
            _ -> {});
    state.putTask(
        "ABC-42",
        TaskState.builder("proj", "/wt", TaskStatus.REVIEWED)
            .mrUrl("http://mr/1")
            .build()
            .withMerged("proj", true));
    ConfigService config = mock(ConfigService.class);
    BranchPosition branchPosition = mock(BranchPosition.class);
    when(config.project("proj"))
        .thenReturn(new ProjectConfig("/srv/proj", "origin/main", "dev", List.of()));
    when(branchPosition.mergedIntoTarget(any(), any(), any())).thenReturn(false);

    new MergedReadJob(
            new MergedRequests(
                state,
                config,
                branchPosition,
                new WorktreeChanges(
                    config,
                    mock(TreeChanges.class),
                    branchPosition,
                    mock(DiffReads.class),
                    mock(ChangedFiles.class)),
                mock(RepoDeparture.class)))
        .runOn(state.tasks());

    assertThat(state.task("ABC-42").orElseThrow().requestsMerged()).isFalse();
  }

  @Test
  void requestIsNotReadWhenTheTaskIsDone() {
    MergedRequests merged = mock(MergedRequests.class);
    TaskState done =
        TaskState.builder("proj", "/wt", TaskStatus.DONE)
            .mrUrl("http://mr/1")
            .build()
            .withMerged("proj", true);

    new MergedReadJob(merged).runOn(Map.of("ABC-42", done));

    verifyNoInteractions(merged);
  }
}
