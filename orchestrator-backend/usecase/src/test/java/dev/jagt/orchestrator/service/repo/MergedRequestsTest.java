package dev.jagt.orchestrator.service.repo;

import static dev.jagt.orchestrator.service.TestRepoChangeBuilder.repoChange;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.repo.TestRequestLabellingBuilder.requestLabelling;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.port.host.Processes;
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
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MergedRequestsTest {

  private final ConfigService config = mock(ConfigService.class);
  private final BranchPosition branchPosition = mock(BranchPosition.class);
  private final WorktreeChanges worktreeChanges = mock(WorktreeChanges.class);
  private final RepoDeparture departure = mock(RepoDeparture.class);

  private final TaskState reviewed =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
          .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
          .build();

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
            new OwedRequests(state, config, worktreeChanges),
            departure);
    when(config.project("proj"))
        .thenReturn(new ProjectConfig("/srv/proj", "origin/main", "dev", List.of()));
    when(branchPosition.mergedIntoTarget(any(), any(), any())).thenReturn(false);
  }

  @Nested
  class GitRead {
    @Test
    void requestReadsNotMergedAgainWhenGitNoLongerFindsItsHeadInTheTarget() {
      state.putTask("ABC-42", reviewed.withRepos(r -> r.withMerged("proj", true)));

      boolean none = requests.refresh("ABC-42");

      assertThat(none).isFalse();
      assertThat(state.task("ABC-42").orElseThrow().placement().requestsMerged()).isFalse();
    }

    @Test
    void dropsWhatGitFoundWhereTheNextRoundLinkedItsRequestDuringTheRead() {
      state.putTask("ABC-42", reviewed);
      when(branchPosition.mergedIntoTarget(any(), any(), any()))
          .thenAnswer(_ -> {
            state.putTask(
                "ABC-42",
                TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
                    .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/2")))
                    .build());
            return true;
          });

      requests.refresh("ABC-42");

      assertThat(state.task("ABC-42").orElseThrow().placement().requestsMerged()).isFalse();
    }

    @Test
    void requestStaysMergedWhenGitCannotBeRead() {
      state.putTask("ABC-42", reviewed.withRepos(r -> r.withMerged("proj", true)));
      when(branchPosition.mergedIntoTarget(any(), any(), any()))
          .thenThrow(new Processes.CommandFailed("fetch failed"));

      boolean none = requests.refresh("ABC-42");

      assertThat(none).isTrue();
    }
  }

  @Nested
  class WorklessRepositories {
    @BeforeEach
    void readsTwoCleanRepositories() {
      when(config.project("api"))
          .thenReturn(new ProjectConfig("/srv/api", "origin/main", "dev", List.of()));
      when(worktreeChanges.snapshot(any(TaskState.class)))
          .thenReturn(
              Map.of(
                  "api", repoChange("api").build(),
                  "proj", repoChange("proj").build()));
    }

    @Test
    void primaryRepositoryHoldingNoWorkLeavesOnceAnotherHoldsRequest() {
      TaskRepo api = TaskRepo.of("api", "/wt-api");
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
              .repos(List.of(api, new TaskRepo("proj", "/wt", null, "http://mr/1")))
              .build());

      requests.refresh("ABC-42");

      verify(departure).leaveWorkless("ABC-42", api, "it holds no work");
    }

    @Test
    void primaryHoldingNoWorkYieldsItsPlaceWhereAnotherHoldsRequest() {
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
              .repos(
                  List.of(
                      TaskRepo.of("api", "/wt-api"),
                      new TaskRepo("proj", "/wt", null, "http://mr/1")))
              .build());

      requests.refresh("ABC-42");

      verify(departure).yieldPrimary("ABC-42");
    }

    @Test
    void primaryHoldingRequestKeepsItsPlace() {
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
              .repos(
                  List.of(
                      new TaskRepo("proj", "/wt", null, "http://mr/1"),
                      TaskRepo.of("api", "/wt-api")))
              .build());

      requests.refresh("ABC-42");

      verify(departure, never()).yieldPrimary("ABC-42");
    }

    @Test
    void repositoryHoldingWorkStaysWhereAnotherHoldsRequest() {
      when(worktreeChanges.snapshot(any(TaskState.class)))
          .thenReturn(
              Map.of(
                  "api", repoChange("api").withUntracked(true).build(),
                  "proj", repoChange("proj").build()));
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
              .repos(
                  List.of(
                      TaskRepo.of("api", "/wt-api"),
                      new TaskRepo("proj", "/wt", null, "http://mr/1")))
              .build());

      requests.refresh("ABC-42");

      verifyNoInteractions(departure);
    }

    @Test
    void repositoryHoldingNoWorkStaysWhereNoRepositoryHoldsRequest() {
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS)
              .repos(List.of(TaskRepo.of("api", "/wt-api"), TaskRepo.of("proj", "/wt")))
              .build());

      requests.refresh("ABC-42");

      verifyNoInteractions(departure);
    }
  }

  @Nested
  class HostWord {
    @Test
    void requestStaysMergedWhereTheHostSaidSoAndGitSeesNoMergeCommit() {
      state.putTask("ABC-42", reviewed.withRepos(r -> r.withMergedByHost("proj")));

      boolean none = requests.refresh("ABC-42");

      assertThat(none).isTrue();
    }

    @Test
    void requestStaysMergedWhereTheHostSaidMergedAndNothingElseIsKnown() {
      state.putTask("ABC-42", reviewed);

      requests.hostSaidMerged(
          "ABC-42", "proj", new Generation(Generation.Kind.ROUND, "http://mr/1"));

      assertThat(state.task("ABC-42").orElseThrow().placement().requestsMerged()).isTrue();
    }

    @Test
    void dropsTheHostsWordReadBeforeTheNextRoundLinkedItsRequest() {
      state.putTask("ABC-42", reviewed);

      requests.hostSaidMerged(
          "ABC-42", "proj", new Generation(Generation.Kind.ROUND, "http://mr/0"));

      assertThat(state.task("ABC-42").orElseThrow().placement().requestsMerged()).isFalse();
    }
  }

  @Nested
  class HostClosedRequests {
    @Test
    void repositoryWhoseRequestTheHostClosedLeavesTheTaskWhereTheDepartureTakesIt() {
      TaskRepo web = new TaskRepo("web", "/web-wt", "git@host:g/web.git", "http://mr/web");
      when(departure.leave("ABC-42", web, "its request was closed on the host")).thenReturn(true);

      boolean left = requests.hostSaidClosed("ABC-42", web);

      assertThat(left).isTrue();
    }

    @Test
    void repositoryTheDepartureKeepsStaysWhoseRequestTheHostClosed() {
      TaskRepo primary = new TaskRepo("api", "/api-wt", "git@host:g/api.git", "http://mr/api");
      when(departure.leave("ABC-42", primary, "its request was closed on the host"))
          .thenReturn(false);

      boolean left = requests.hostSaidClosed("ABC-42", primary);

      assertThat(left).isFalse();
    }
  }
}
