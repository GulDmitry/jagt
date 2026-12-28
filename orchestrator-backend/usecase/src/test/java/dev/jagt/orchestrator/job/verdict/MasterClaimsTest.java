package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterClaimsBuilder.masterClaims;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.report.TestAgentStatusReportsBuilder.agentStatusReports;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.session.LinkRefusals;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.Repos.RecordedRequest;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterClaimsTest {

  @TempDir private Path root;

  @Test
  void readyRoundOnShippedRequestLandsOutForReviewOnThatRequest() {
    StateService state = stateService().withRoot(root).build();
    ConfigService config = mock(ConfigService.class);
    when(config.load()).thenReturn(ConfigFile.defaults());
    MasterClaims claims =
        masterClaims()
            .build(
                state,
                new FakeClock(),
                agentStatusReports()
                    .build(state, mock(LinkRefusals.class), mock(WorktreeChanges.class), config));
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
            .repos(
                List.of(
                    TaskRepo.of("proj", root.toString())
                        .withMrUrl("https://gitlab.example/g/p/-/merge_requests/7")))
            .build());

    claims.waitingOnItsRequest(
        "ABC-1", new RecordedRequest.Recorded("https://gitlab.example/g/p/-/merge_requests/7"));

    TaskState landed = state.task("ABC-1").orElseThrow();
    assertThat(landed.standing().status()).isEqualTo(TaskStatus.CI_POLLING);
    assertThat(landed.placement().mrUrl())
        .isEqualTo("https://gitlab.example/g/p/-/merge_requests/7");
  }
}
