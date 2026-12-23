package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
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
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.Untaken;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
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
  void handsGreenVerificationToReviewRatherThanVerifyingItAgain() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.VERIFYING).build());
    when(configService.load()).thenReturn(verifying);

    reports.verified(true, "verified", "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.REVIEW_PENDING);
  }

  @Nested
  class Answers {
    private final ConfigFile.ArbiterConfig actMaster =
        new ConfigFile.ArbiterConfig("act", null, null, null, null);

    @Test
    void tellsTheSessionItsHandBackIsWaitingOnVerificationRatherThanOnTheHuman() {
      state.putTask("ABC-1", inProgress);
      when(configService.load()).thenReturn(verifying);

      String answer = reports.report(TaskStatus.REVIEW_PENDING, "done", "ABC-1");

      assertThat(answer).contains("VERIFYING");
    }

    @Test
    void tellsTheSessionTheMasterReadsItsHandBackNext() {
      state.putTask("ABC-1", inProgress);
      when(configService.load()).thenReturn(ConfigFile.defaults().withArbiter(actMaster));

      String answer = reports.report(TaskStatus.REVIEW_PENDING, "done", "ABC-1");

      assertThat(answer)
          .isEqualTo(
              "Task ABC-1 -> REVIEW_PENDING (done); the arbiter reads this round next;"
                  + " end your turn");
    }

    @Test
    void truncatesStatusMessageToOneDashboardLineWhenAgentSendsAnEssay() {
      state.putTask("ABC-1", inProgress);
      when(configService.load()).thenReturn(ConfigFile.defaults());

      reports.report(TaskStatus.IN_PROGRESS, "root cause\nanalysis ".repeat(20), "ABC-1");

      String stored = state.task("ABC-1").orElseThrow().standing().message();
      assertThat(stored).hasSizeLessThanOrEqualTo(100).doesNotContain("\n").endsWith("…");
    }

    @Test
    void tellsTheSessionItsHandBackIsVerifiedBeforeTheMasterReadsIt() {
      state.putTask("ABC-1", inProgress);
      when(configService.load()).thenReturn(verifying.withArbiter(actMaster));

      String answer = reports.report(TaskStatus.REVIEW_PENDING, "done", "ABC-1");

      assertThat(answer)
          .endsWith(
              "verification runs first, and the arbiter reads this round once it passes;"
                  + " end your turn");
    }

    @Test
    void answersSessionsReportWithTheStatusItLandedOnAndItsOwnWords() {
      state.putTask("ABC-1", inProgress);
      when(configService.load()).thenReturn(ConfigFile.defaults());

      String answer =
          reports.report(
              new AgentStatusMessage("IN_PROGRESS", "working", null, null, Map.of()), "ABC-1");

      assertThat(answer).isEqualTo("Task ABC-1 -> IN_PROGRESS (working)");
    }

    @Test
    void answersVerificationVerdictWithTheStatusItLanded() {
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.VERIFYING).build());
      when(configService.load()).thenReturn(ConfigFile.defaults());

      String answer = reports.verified(true, "checks green", "ABC-1");

      assertThat(answer).startsWith("Task ABC-1 -> REVIEW_PENDING (checks green)");
    }

    @Test
    void answersTheUntakenRoundOnlyWhereTheSessionsReportNamesItsTag() {
      TaskState working =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .ticket(tb -> tb.alias("a1"))
              .round(rb -> rb.untaken(new Untaken("a1b2c3d4e5f60718", List.of(), "ROUND")))
              .build();
      state.putTask("ABC-1", working);
      state.putTask("ABC-2", working);
      when(configService.load()).thenReturn(ConfigFile.defaults());

      reports.report(
          new AgentStatusMessage(
              "IN_PROGRESS", "answered the previous round", null, null, Map.of()),
          "ABC-1");
      reports.report(
          new AgentStatusMessage("IN_PROGRESS", "done, round a1b2c3d4", null, null, Map.of()),
          "ABC-2");

      assertThat(state.task("ABC-1").orElseThrow().round().untaken()).isNotNull();
      assertThat(state.task("ABC-2").orElseThrow().round().untaken()).isNull();
    }

    @Test
    void closesTheTurnSessionsReportAnswersAndLeavesOpenTheOneJagtsOwnReportDoesNot() {
      TaskState working =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .ticket(tb -> tb.alias("a1"))
              .work(wb -> wb.turn(Turn.none().relayed("round", "d1", "", 100)))
              .build();
      state.putTask("ABC-1", working);
      state.putTask("ABC-2", working);
      when(configService.load()).thenReturn(ConfigFile.defaults());

      reports.report(
          new AgentStatusMessage("IN_PROGRESS", "working", null, null, Map.of()), "ABC-1");
      reports.report(TaskStatus.IN_PROGRESS, "working", "ABC-2");

      assertThat(state.task("ABC-1").orElseThrow().work().turnOrNone().open()).isFalse();
      assertThat(state.task("ABC-2").orElseThrow().work().turnOrNone().open()).isTrue();
    }
  }

  @Nested
  class Outcomes {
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
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("https://host/mr/1")))
              .ticket(tb -> tb.alias("a1"))
              .build());
      when(worktreeChanges.anyUncommitted(any())).thenReturn(true);
      when(configService.load()).thenReturn(ConfigFile.defaults());

      reports.report(
          new AgentStatusMessage("REVIEW_PENDING", "already handled", "no_changes", null, Map.of()),
          "ABC-1");

      assertThat(state.task("ABC-1").orElseThrow().standing().report())
          .isEqualTo(AgentReport.PLAIN);
    }

    @ParameterizedTest
    @ValueSource(strings = {"no_changes", "no-changes", "no changes"})
    void keepsNoChangesRoundThatTheWorktreeBearsOut(String outcome) {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("https://host/mr/1")))
              .ticket(tb -> tb.alias("a1"))
              .build());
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
}
