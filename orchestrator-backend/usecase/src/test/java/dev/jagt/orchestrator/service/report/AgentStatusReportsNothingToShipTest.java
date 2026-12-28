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
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AgentStatusReportsNothingToShipTest {

  private final WorktreeChanges worktreeChanges = mock(WorktreeChanges.class);
  private final ConfigService configService = mock(ConfigService.class);

  @TempDir private Path root;

  private StateService state;
  private AgentStatusReports reports;

  @BeforeEach
  void wireReports() {
    state = TestStateServiceBuilder.stateService().withRoot(root).build();
    when(configService.project("proj")).thenReturn(projectConfig().build());
    when(configService.load()).thenReturn(ConfigFile.defaults());
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    reports =
        agentStatusReports().build(state, mock(LinkRefusals.class), worktreeChanges, configService);
  }

  @ParameterizedTest
  @CsvSource(
      value = {"NIL,NO_CHANGES", "question,QUESTION", "permission,PERMISSION"},
      nullValues = "NIL")
  void recordsHandBackWithNothingToShipAndNoRequestAsNoChangesUnlessItAsksSomething(
      String outcome, AgentReport recorded) {
    reports.report(
        new AgentStatusMessage("REVIEW_PENDING", "nothing to edit", outcome, null, Map.of()),
        "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().standing().report()).isEqualTo(recorded);
  }

  @Test
  void logsTheOverrulingOfHandBackThatHadNothingToShip() {
    try (FakeLogCapture log = new FakeLogCapture(AgentStatusReports.class)) {

      reports.report(
          new AgentStatusMessage("REVIEW_PENDING", "nothing to edit", null, null, Map.of()),
          "ABC-1");

      assertThat(log.events())
          .filteredOn(event -> "report overruled".equals(event.getMessage()))
          .singleElement()
          .satisfies(event ->
              assertThat(event.getKeyValuePairs())
                  .extracting(pair -> pair.key + "=" + pair.value)
                  .contains("task=ABC-1", "cause=nothing to ship"));
    }
  }

  @Test
  void logsTheOverrulingOfNoChangesClaimOverRoundThatHoldsWork() {
    when(worktreeChanges.snapshot(any(TaskState.class)))
        .thenReturn(Map.of("proj", repoChange("proj").withAheadOfTarget(true).build()));
    try (FakeLogCapture log = new FakeLogCapture(AgentStatusReports.class)) {

      reports.report(
          new AgentStatusMessage("REVIEW_PENDING", "nothing to do", "no_changes", null, Map.of()),
          "ABC-1");

      assertThat(log.events())
          .filteredOn(event -> "report overruled".equals(event.getMessage()))
          .singleElement()
          .satisfies(event ->
              assertThat(event.getKeyValuePairs())
                  .extracting(pair -> pair.key + "=" + pair.value)
                  .contains("cause=work held"));
    }
  }

  @Test
  void recordsRoundWithDiffWhenNoChangesClaimMeetsCommitItsTargetLacks() {
    when(worktreeChanges.snapshot(any(TaskState.class)))
        .thenReturn(Map.of("proj", repoChange("proj").withAheadOfTarget(true).build()));

    reports.report(
        new AgentStatusMessage("REVIEW_PENDING", "nothing to do", "no_changes", null, Map.of()),
        "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().standing().report()).isEqualTo(AgentReport.PLAIN);
  }
}
