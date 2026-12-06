package dev.jagt.orchestrator.service.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.RoundOutcome;
import dev.jagt.orchestrator.service.RoundReading;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestStateServiceBuilder;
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
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReviewSweepServiceRepositoriesTest {

  @Test
  void relaysTheOtherRequestsThreadsWhereThePrimaryRepositoryHoldsNoChange(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        TaskState.builder(
                List.of(
                    TaskRepo.of("api", "/wt-api"),
                    new TaskRepo("web", "/wt-web", "git@host:g/web.git", "http://mr/web")),
                TaskStatus.CI_POLLING)
            .alias("a1")
            .build());
    ConfigService config = mock(ConfigService.class);
    ProjectConfig project = new ProjectConfig("/srv/repo", "origin/main", "dev", List.of());
    when(config.load())
        .thenReturn(ConfigFile.defaults().withProjects(Map.of("api", project, "web", project)));
    when(config.project(anyString())).thenReturn(project);
    TreeChanges treeChanges = mock(TreeChanges.class);
    when(treeChanges.hasUncommittedChanges(any(), any())).thenReturn(true);
    ReviewFacts threads =
        new ReviewFacts(
            new ReviewFacts.Request(true, false, false, false, 0),
            new ReviewFacts.Pipeline("success", "", ""),
            new ReviewFacts.Discussion(List.of("rename the field"), List.of(), List.of()));
    ReviewRound reviewRound = mock(ReviewRound.class);
    when(reviewRound.read("ABC-42", "web", "http://mr/web"))
        .thenReturn(new Answer<>(Optional.of(threads), TokenUsage.NONE));
    RoundOutcome outcome = mock(RoundOutcome.class);
    when(outcome.settle(eq("ABC-42"), eq("web"), eq("http://mr/web"), eq(threads), any(), any()))
        .thenReturn(
            new ReviewSweepService.SweepResult(
                ReviewSweepService.SweepResult.Kind.RELAYED, "relayed"));
    ReviewSweepService sweep =
        new ReviewSweepService(
            state,
            new RoundReading(
                state,
                reviewRound,
                new MergedRequests(
                    state,
                    config,
                    mock(BranchPosition.class),
                    new WorktreeChanges(
                        config,
                        treeChanges,
                        mock(BranchPosition.class),
                        mock(DiffReads.class),
                        mock(ChangedFiles.class)),
                    mock(RepoDeparture.class))),
            outcome);

    var result = sweep.sweep("ABC-42");

    assertThat(result.kind()).isEqualTo(ReviewSweepService.SweepResult.Kind.RELAYED);
  }
}
