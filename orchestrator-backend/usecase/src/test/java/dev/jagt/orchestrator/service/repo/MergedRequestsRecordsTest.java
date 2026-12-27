package dev.jagt.orchestrator.service.repo;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.repo.TestRequestLabellingBuilder.requestLabelling;
import static dev.jagt.orchestrator.service.repo.TestReviewedTaskBuilder.reviewedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.git.BranchPosition;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MergedRequestsRecordsTest {

  private final ConfigService config = mock(ConfigService.class);
  private final BranchPosition branchPosition = mock(BranchPosition.class);

  private final TaskState reviewed = reviewedTask().build();

  @TempDir private Path root;

  private StateService state;
  private MergedRequests requests;

  @BeforeEach
  void readsMergedRequestsOverTheTempState() {
    state = stateService().withRoot(root).build();
    requests =
        new MergedRequests(
            state,
            requestLabelling().build(),
            branchPosition,
            new OwedRequests(state, config, mock(WorktreeChanges.class)),
            mock(RepoDeparture.class));
    when(config.project("proj"))
        .thenReturn(new ProjectConfig("/srv/proj", "origin/main", "dev", List.of()));
  }

  @Test
  void readsMergeAgainstTheRequestsTargetBranch() {
    state.putTask("ABC-42", reviewed);

    requests.refresh("ABC-42");

    verify(branchPosition).mergedIntoTarget(any(), any(), eq("main"));
  }

  @Test
  void logsRequestMergedByGitWhereGitFindsItMergedAndTheTaskHeldNone() {
    state.putTask("ABC-42", reviewed);
    when(branchPosition.mergedIntoTarget(any(), any(), any())).thenReturn(true);

    try (FakeLogCapture log = new FakeLogCapture(MergedRequests.class)) {
      requests.refresh("ABC-42");

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getFormattedMessage()).isEqualTo("request merged");
            assertThat(event.getKeyValuePairs().toString()).contains("ABC-42", "git");
          });
    }
  }

  @Test
  void logsRequestNoLongerMergedWhereGitNoLongerFindsWhatTheTaskHeldMerged() {
    state.putTask("ABC-42", reviewed.withRepos(r -> r.withMerged("proj", true)));

    try (FakeLogCapture log = new FakeLogCapture(MergedRequests.class)) {
      requests.refresh("ABC-42");

      assertThat(log.events())
          .singleElement()
          .extracting(event -> event.getFormattedMessage())
          .isEqualTo("request no longer merged");
    }
  }

  @Test
  void recordsNothingWhereGitSaysWhatTheTaskAlreadyHolds() {
    state.putTask("ABC-42", reviewed.withRepos(r -> r.withMerged("proj", true)));
    when(branchPosition.mergedIntoTarget(any(), any(), any())).thenReturn(true);

    try (FakeLogCapture log = new FakeLogCapture(MergedRequests.class)) {
      requests.refresh("ABC-42");

      assertThat(log.events()).isEmpty();
    }
  }

  @Test
  void recordsNothingWhereTheHostsWordIsAlreadyHeld() {
    state.putTask("ABC-42", reviewed.withRepos(r -> r.withMergedByHost("proj")));

    try (FakeLogCapture log = new FakeLogCapture(MergedRequests.class)) {
      requests.hostSaidMerged(
          "ABC-42", "proj", new Generation(Generation.Kind.ROUND, "http://mr/1"));

      assertThat(log.events()).isEmpty();
    }
  }

  @Test
  void recordsTheHostsWordForTheProjectItNamesNotForAnotherOneHeld() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
            .repos(
                List.of(
                    TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1"),
                    TaskRepo.of("web", "/web-wt").withMrUrl("http://mr/2")))
            .build()
            .withRepos(r -> r.withMergedByHost("web")));

    try (FakeLogCapture log = new FakeLogCapture(MergedRequests.class)) {
      requests.hostSaidMerged(
          "ABC-42", "proj", new Generation(Generation.Kind.ROUND, "http://mr/1"));

      assertThat(log.events()).hasSize(1);
    }
  }
}
