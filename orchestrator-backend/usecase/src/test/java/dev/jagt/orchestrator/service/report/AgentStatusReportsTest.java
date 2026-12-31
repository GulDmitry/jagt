package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
import static dev.jagt.orchestrator.service.TestRepoChangeBuilder.repoChange;
import static dev.jagt.orchestrator.service.report.TestAgentStatusReportsBuilder.agentStatusReports;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestStateServiceBuilder;
import dev.jagt.orchestrator.service.session.LinkRefusals;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AgentStatusReportsTest {

  private final LinkRefusals refusals = mock(LinkRefusals.class);
  private final WorktreeChanges worktreeChanges = mock(WorktreeChanges.class);
  private final ConfigService configService = mock(ConfigService.class);

  private final ConfigFile verifying =
      ConfigFile.defaults()
          .withProjects(
              Map.of(
                  "proj", projectConfig().withVerifyCommand(List.of("./gradlew", "test")).build()));

  private final TaskState inProgress = aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build();

  @TempDir private Path root;

  private StateService state;
  private AgentStatusReports reports;

  @BeforeEach
  void wireReports() {
    state = TestStateServiceBuilder.stateService().withRoot(root).build();
    when(configService.project("proj")).thenReturn(projectConfig().build());
    reports = agentStatusReports().build(state, refusals, worktreeChanges, configService);
  }

  @Test
  void recordsOnTheSessionThatTheTurnReportedWhenReportLands() {
    state.putTask("ABC-1", inProgress);
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(TaskStatus.IN_PROGRESS, "going on", "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().work().session().reportedAt()).isPositive();
  }

  @Test
  void signsTheSessionAtTheMomentTheReportedStatusLands() {
    state.putTask("ABC-1", inProgress);
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(TaskStatus.REVIEW_PENDING, "ready", "ABC-1");

    TaskState landed = state.task("ABC-1").orElseThrow();
    assertThat(landed.standing().status()).isEqualTo(TaskStatus.REVIEW_PENDING);
    assertThat(landed.work().session().reportedAt()).isEqualTo(landed.standing().statusSince());
  }

  @Test
  void handsGreenVerificationToReviewRatherThanVerifyingItAgain() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.VERIFYING).build());
    when(configService.load()).thenReturn(verifying);

    reports.verified(true, "verified", "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.REVIEW_PENDING);
  }

  @Test
  void readsTheOutcomeFromTheArgumentWhenTheMessageCarriesNoMarker() {
    state.putTask("ABC-1", inProgress);
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(
        new AgentStatusMessage(
            "IN_PROGRESS", "which cache should this use", "question", null, Map.of()),
        "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().standing().report())
        .isEqualTo(AgentReport.QUESTION);
  }

  @Test
  void recordsRoundWithDiffWhenTheWorktreeContradictsNoChangesClaim() {
    state.putTask("ABC-1", agentStatusReports().openRequestTask());
    when(worktreeChanges.snapshot(any(TaskState.class)))
        .thenReturn(Map.of("proj", repoChange("proj").withUntracked(true).build()));
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(
        new AgentStatusMessage("REVIEW_PENDING", "already handled", "no_changes", null, Map.of()),
        "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().standing().report()).isEqualTo(AgentReport.PLAIN);
  }

  @ParameterizedTest
  @ValueSource(strings = {"no_changes", "no-changes", "no changes"})
  void keepsNoChangesRoundThatTheWorktreeBearsOut(String outcome) {
    state.putTask("ABC-1", agentStatusReports().openRequestTask());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(
        new AgentStatusMessage("REVIEW_PENDING", "already handled", outcome, null, Map.of()),
        "ABC-1");

    TaskState after = state.task("ABC-1").orElseThrow();
    assertThat(after.standing().report()).isEqualTo(AgentReport.NO_CHANGES);
    assertThat(after.standing().message()).isEqualTo("already handled");
  }

  @Test
  void marksQuestionStoppedOnDeniedCallAsPermissionOnlyTheHumanGrants() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.DEPLOY_CONFLICT).build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(
        new AgentStatusMessage(
            "IN_PROGRESS", "edits in the deploy worktree denied", "permission", null, Map.of()),
        "ABC-1");

    TaskState after = state.task("ABC-1").orElseThrow();
    assertThat(after.standing().report()).isEqualTo(AgentReport.PERMISSION);
    assertThat(after.standing().message()).isEqualTo("edits in the deploy worktree denied");
  }
}
