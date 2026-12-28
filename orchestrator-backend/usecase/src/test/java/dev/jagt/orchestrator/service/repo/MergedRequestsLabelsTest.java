package dev.jagt.orchestrator.service.repo;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.repo.TestRequestLabelsConfigBuilder.requestLabelsConfig;
import static dev.jagt.orchestrator.service.repo.TestReviewedTaskBuilder.reviewedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.git.BranchPosition;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MergedRequestsLabelsTest {

  private final ConfigService config = mock(ConfigService.class);
  private final BranchPosition branchPosition = mock(BranchPosition.class);
  private final CodeHost codeHost = mock(CodeHost.class, _ -> Answer.unavailable());

  private final TaskState reviewed = reviewedTask().build();

  @TempDir private Path root;

  private StateService state;
  private MergedRequests requests;

  @BeforeEach
  void readsMergedRequestsOverTheTempStateWithLabelsNamed() {
    state = stateService().withRoot(root).build();
    requests =
        new MergedRequests(
            state,
            new RequestLabelling(
                codeHost,
                requestLabelsConfig().withLabels(Map.of("merged", List.of("clean-merge"))).build()),
            branchPosition,
            new OwedRequests(state, config, mock(WorktreeChanges.class)),
            mock(RepoDeparture.class));
    when(config.project("proj"))
        .thenReturn(new ProjectConfig("/srv/proj", "origin/main", "dev", List.of()));
  }

  @Test
  @Tag("scenario:git/the-three-events")
  void requestGitFindsMergedGetsTheMergedLabelsOfItsProject() {
    state.putTask("ABC-42", reviewed);
    when(branchPosition.mergedIntoTarget(any(), any(), any())).thenReturn(true);

    requests.refresh("ABC-42");

    verify(codeHost).labelRequest("proj", "http://mr/1", List.of("clean-merge"));
  }

  @Test
  void requestGitNoLongerFindsMergedGetsNoMergedLabel() {
    state.putTask("ABC-42", reviewed.withRepos(r -> r.withMerged("proj", true)));

    requests.refresh("ABC-42");

    verify(codeHost, never()).labelRequest(any(), any(), any());
  }

  @Test
  void requestGitFindsStillMergedGetsNoSecondMergedLabel() {
    state.putTask("ABC-42", reviewed.withRepos(r -> r.withMerged("proj", true)));
    when(branchPosition.mergedIntoTarget(any(), any(), any())).thenReturn(true);

    requests.refresh("ABC-42");

    verify(codeHost, never()).labelRequest(any(), any(), any());
  }

  @Test
  void requestTheHostAlreadySaidMergedGetsNoSecondMergedLabel() {
    state.putTask("ABC-42", reviewed.withRepos(r -> r.withMergedByHost("proj")));

    requests.hostSaidMerged("ABC-42", "proj", new Generation(Generation.Kind.ROUND, "http://mr/1"));

    verify(codeHost, never()).labelRequest(any(), any(), any());
  }

  @Test
  void requestOfAnotherProjectTheHostSaidMergedDoesNotHoldTheWordOfThisOne() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
            .repos(
                List.of(
                    TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1"),
                    TaskRepo.of("web", "/wt-web").withMrUrl("http://mr/2")))
            .build()
            .withRepos(r -> r.withMergedByHost("web")));

    requests.hostSaidMerged("ABC-42", "proj", new Generation(Generation.Kind.ROUND, "http://mr/1"));

    verify(codeHost).labelRequest("proj", "http://mr/1", List.of("clean-merge"));
  }

  @Test
  void missingTaskHasNoRequestsMergedWhereNoneIsRead() {
    assertThat(requests.refresh("ABC-99")).isFalse();
  }

  @Test
  @Tag("scenario:git/the-three-events")
  void requestTheHostSaidMergedGetsTheMergedLabelsOfItsProject() {
    state.putTask("ABC-42", reviewed);

    requests.hostSaidMerged("ABC-42", "proj", new Generation(Generation.Kind.ROUND, "http://mr/1"));

    verify(codeHost).labelRequest("proj", "http://mr/1", List.of("clean-merge"));
  }
}
