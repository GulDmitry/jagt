package dev.jagt.orchestrator.job.merged;

import static dev.jagt.orchestrator.service.repo.TestRequestLabellingBuilder.requestLabelling;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.git.BranchPosition;
import dev.jagt.orchestrator.service.repo.MergedRequests;
import dev.jagt.orchestrator.service.repo.OwedRequests;
import dev.jagt.orchestrator.service.repo.RepoDeparture;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class MergedReadJobTest {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  @Test
  void taskIsShippedAndPolledAgainWhenTheBaseWasResetUnderItsMergedRequest(@TempDir Path root) {
    StateService state =
        new StateService(
            new JsonMapper(),
            new Layout(root.resolve("data"), root.resolve("state.json")),
            REDUCER,
            _ -> {});
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .build()
            .withRepos(r -> r.withMerged("proj", true)));
    ConfigService config = mock(ConfigService.class);
    BranchPosition branchPosition = mock(BranchPosition.class);
    when(config.project("proj"))
        .thenReturn(new ProjectConfig("/srv/proj", "origin/main", "dev", List.of()));
    when(branchPosition.mergedIntoTarget(any(), any(), any())).thenReturn(false);

    new MergedReadJob(
            new MergedRequests(
                state,
                requestLabelling().build(),
                branchPosition,
                new OwedRequests(state, config, mock(WorktreeChanges.class)),
                mock(RepoDeparture.class)),
            mock(UnrecordedRequests.class))
        .runOn(state.tasks());

    assertThat(state.task("ABC-42").orElseThrow().placement().requestsMerged()).isFalse();
  }

  @Test
  void requestIsNotReadWhenTheTaskIsDone() {
    MergedRequests merged = mock(MergedRequests.class);
    TaskState done =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .build()
            .withRepos(r -> r.withMerged("proj", true));

    new MergedReadJob(merged, mock(UnrecordedRequests.class)).runOn(Map.of("ABC-42", done));

    verifyNoInteractions(merged);
  }
}
