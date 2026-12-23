package dev.jagt.orchestrator.flow.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class DashboardLineTest {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  @Nested
  class LineVisibility {
    @ParameterizedTest
    @CsvSource(
        nullValues = "SILENT",
        value = {
          "IN_PROGRESS,some progress note",
          "SHIPPING,shipping",
          "NEW,SILENT",
          "REVIEW_PENDING,SILENT"
        })
    void showsNoDetailWhileThereIsNothingForHumanToActOn(TaskStatus status, String message) {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", status).standing(sb -> sb.message(message)).build();

      assertThat(DashboardLine.forTask(task, null, null, null).text()).isEmpty();
    }

    @Test
    void saysTheTaskWaitsOnTheLostReachHoldingItsStep() {
      TaskState task = TaskStateBuilder.of("p", "/wt", TaskStatus.APPROVED).build();

      DashboardLine.Line line =
          DashboardLine.forTask(task, null, null, "gh at git.example.test: token rejected");

      assertThat(line.text()).isEqualTo("WAITS ON gh at git.example.test: token rejected");
    }

    @ParameterizedTest
    @EnumSource(
        value = TaskStatus.class,
        names = {"REVIEW_PENDING", "CI_POLLING", "REVIEWED", "APPROVED", "DEPLOYED", "REVERTED"})
    void saysNothingAboutRequestEverySurfaceCanLinkToItself(TaskStatus status) {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", status)
              .repos(
                  List.of(TaskRepo.of("p", "/wt").withMrUrl("https://gitlab/x/-/merge_requests/9")))
              .build();

      assertThat(
              DashboardLine.forTask(task, "https://gitlab/x/-/merge_requests/9", null, null).text())
          .isEmpty();
    }

    @Test
    void saysSoWhenTheTaskHasRequestNothingCanLinkTo() {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", TaskStatus.REVIEWED)
              .repos(List.of(TaskRepo.of("p", "/wt").withMrUrl("javascript:alert(1)")))
              .build();

      assertThat(DashboardLine.forTask(task, null, null, null).text())
          .isEqualTo("PROBLEM: review request link unusable: javascript:alert(1)");
    }

    @Test
    void saysNothingAboutRequestReviewedTaskDoesNotHaveYet() {
      TaskState task = TaskStateBuilder.of("p", "/wt", TaskStatus.REVIEWED).build();

      assertThat(DashboardLine.forTask(task, null, null, null).text()).isEmpty();
    }

    @Test
    void saysTheRoundChangedNothing() {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", TaskStatus.REVIEW_PENDING)
              .repos(List.of(TaskRepo.of("p", "/wt").withMrUrl("https://host/mr/440")))
              .standing(
                  sb -> sb.message("every comment already handled").report(AgentReport.NO_CHANGES))
              .build();

      assertThat(DashboardLine.forTask(task, "https://host/mr/440", null, null).text())
          .isEqualTo(
              "ANSWERED: every comment already handled"
                  + " — the open threads are the reviewer's to close");
    }

    @ParameterizedTest
    @CsvSource({"failed", "running", "success"})
    void leavesTheChecksToWhicheverSurfaceIsShowingThem(String pipelineStatus) {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", TaskStatus.CI_POLLING)
              .repos(List.of(TaskRepo.of("p", "/wt").withMrUrl("https://host/mr/501")))
              .build()
              .withChecks(c -> c.toBuilder().pipelineStatus(pipelineStatus).build());

      assertThat(DashboardLine.forTask(task, "https://host/mr/501", null, null).text()).isEmpty();
    }
  }

  @Nested
  class LineKindAndShout {
    @ParameterizedTest
    @CsvSource(
        nullValues = "-",
        value = {
          "CI_FAILED,checks red,PLAIN,PROBLEM",
          "DEPLOY_CONFLICT,-,PLAIN,YOURS",
          "IN_PROGRESS,FE or BE,QUESTION,YOURS",
          "REVIEW_PENDING,all handled,NO_CHANGES,NOTE",
          "IN_PROGRESS,step 2,PLAIN,NONE"
        })
    void namesWhatKindOfLineItIsSoNoReaderParsesItsWords(
        TaskStatus status, String message, AgentReport report, DashboardLine.Kind kind) {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", status)
              .standing(sb -> sb.message(message).report(report))
              .build();

      assertThat(DashboardLine.forTask(task, null, null, null).kind()).isEqualTo(kind);
    }

    @Test
    void shoutsInCapsWhenPipelineFailed() {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", TaskStatus.CI_FAILED)
              .repos(List.of(TaskRepo.of("p", "/wt").withMrUrl("https://mr")))
              .standing(sb -> sb.message("trigger_commons failed"))
              .build();

      assertThat(DashboardLine.forTask(task, "https://mr", null, null).text())
          .startsWith("PROBLEM: ")
          .contains("trigger_commons");
    }

    @Test
    void shoutsNeedsInputWhenAgentIsBlocked() {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.message("FE or BE decision").report(AgentReport.QUESTION))
              .build();

      assertThat(DashboardLine.forTask(task, null, null, null).text())
          .isEqualTo("NEEDS INPUT: FE or BE decision");
    }

    @ParameterizedTest
    @EnumSource(
        value = TaskStatus.class,
        names = {"IN_PROGRESS", "SHIPPING"})
    void shoutsThatAnAgentTheWatchdogFoundSilentIsNowTheHumansProblem(TaskStatus status) {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", status)
              .standing(sb -> sb.message("step 2"))
              .work(wb ->
                  wb.session(
                      Session.defaults()
                          .withHalt(
                              new Session.Halt(
                                  Session.Halt.Kind.GONE, 1_000, "waiting for input"))))
              .build();

      assertThat(DashboardLine.forTask(task, null, null, null).text())
          .isEqualTo("NEEDS YOU: session silent: the session ended: waiting for input");
    }

    @Test
    void shoutsNeedsInputRatherThanTheMrLinkWhenReviewRoundEndedInQuestion() {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", TaskStatus.REVIEW_PENDING)
              .repos(List.of(TaskRepo.of("p", "/wt").withMrUrl("https://host/mr/425")))
              .standing(sb -> sb.message("cache or index?").report(AgentReport.QUESTION))
              .build();

      assertThat(DashboardLine.forTask(task, "https://host/mr/425", null, null).text())
          .isEqualTo("NEEDS INPUT: cache or index?");
    }

    @ParameterizedTest
    @EnumSource(
        value = TaskStatus.class,
        names = {"CI_POLLING", "REVIEWED", "APPROVED"})
    void shoutsNeedsInputForQuestionAskedFromStatusThatWaitsOnSomebodyElse(TaskStatus status) {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", status)
              .repos(List.of(TaskRepo.of("p", "/wt").withMrUrl("https://host/mr/425")))
              .standing(sb -> sb.message("cache or index?").report(AgentReport.QUESTION))
              .build();

      assertThat(DashboardLine.forTask(task, "https://host/mr/425", null, null).text())
          .isEqualTo("NEEDS INPUT: cache or index?");
    }
  }

  @Nested
  class DeployConflictLine {
    @Test
    void flagsThatDeployConflictNeedsTheHuman() {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", TaskStatus.DEPLOY_CONFLICT)
              .standing(sb -> sb.message("resolve conflict in /repos/ABC-1-deploy"))
              .build();

      assertThat(DashboardLine.forTask(task, null, null, null).text())
          .startsWith("NEEDS YOU: ")
          .contains("ABC-1-deploy");
    }

    @Test
    void saysWhereAndSinceWhenDeployConflictStoppedMoving() {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", TaskStatus.DEPLOY_CONFLICT)
              .standing(
                  sb -> sb.lastActiveAt(1_000).message("resolve conflict in /src/ABC-42-deploy"))
              .build();
      TaskState opened =
          REDUCER
              .deploys()
              .deployStepped(
                  task, new DeployStep.Opened(List.of(Deployment.Target.of("p", "dev"))), 1_000);
      TaskState conflicted =
          REDUCER
              .deploys()
              .deployStepped(opened, new DeployStep.Conflicted("p", Deployment.Cause.MERGE), 1_000);
      TaskState seen =
          REDUCER
              .deploys()
              .deployStepped(
                  conflicted, new DeployStep.Seen(new Conflict.Progress(7, 0, "d")), 1_000);
      TaskState stalled =
          REDUCER
              .deploys()
              .deployStepped(
                  seen,
                  new DeployStep.Told(
                      "7 paths unmerged, 0 staged in "
                          + "/src/ABC-42-deploy, unchanged since 1970-01-01T00:00:00Z"),
                  1_201_000);

      assertThat(DashboardLine.forTask(stalled, null, null, null).text())
          .isEqualTo(
              "NEEDS YOU: the deploy conflict stopped moving: 7 paths unmerged, 0 staged in"
                  + " /src/ABC-42-deploy, unchanged since 1970-01-01T00:00:00Z");
    }

    @Test
    void dropsTheStalledConflictLineWhereTheConflictedRepositoryLeftTheTask() {
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.DEPLOY_CONFLICT)
              .repos(
                  List.of(
                      new TaskRepo("alpha", "/alpha-wt", "git@host:g/alpha.git", "http://mr/alpha"),
                      new TaskRepo("beta", "/beta-wt", "git@host:g/beta.git", "http://mr/beta")))
              .standing(sb -> sb.lastActiveAt(1_000))
              .build();
      TaskState opened =
          REDUCER
              .deploys()
              .deployStepped(
                  task,
                  new DeployStep.Opened(
                      List.of(
                          Deployment.Target.of("alpha", "dev"),
                          Deployment.Target.of("beta", "dev"))),
                  1_000);
      TaskState merged =
          REDUCER
              .deploys()
              .deployStepped(
                  REDUCER
                      .deploys()
                      .deployStepped(opened, new DeployStep.Merged("alpha", "a1"), 1_000),
                  new DeployStep.Merged("beta", "b1"),
                  1_000);
      TaskState red =
          REDUCER
              .deploys()
              .deployStepped(
                  merged, new DeployStep.Conflicted("beta", Deployment.Cause.RED_PIPELINE), 1_000);
      TaskState seen =
          REDUCER
              .deploys()
              .deployStepped(red, new DeployStep.Seen(new Conflict.Progress(7, 0, "d")), 1_000);
      TaskState stalled =
          REDUCER.deploys().deployStepped(seen, new DeployStep.Told("pipeline red"), 1_201_000);
      assertThat(DashboardLine.forTask(stalled, null, null, null).text())
          .contains("stopped moving");

      TaskState left = REDUCER.repos().repoLeft(stalled, "beta", 1_300_000);

      assertThat(DashboardLine.forTask(left, null, null, null).text())
          .doesNotContain("stopped moving");
    }

    @Test
    void namesWhatGitNowObeysAsTheHumansMove() {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", TaskStatus.APPROVED)
              .gate(gb ->
                  gb.gitTrust(
                      GitTrust.of(Map.of()).withChanged("core.fsmonitor in /r/.git/config added")))
              .build();

      assertThat(DashboardLine.forTask(task, null, null, null))
          .isEqualTo(
              new DashboardLine.Line(
                  DashboardLine.Kind.YOURS, "NEEDS YOU: core.fsmonitor in /r/.git/config added"));
    }

    @Test
    void namesTheRevertWhenStalledConflictIsRevertsOne() {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", TaskStatus.DEPLOY_CONFLICT)
              .standing(sb -> sb.lastActiveAt(1_000))
              .build();
      TaskState opened =
          REDUCER
              .deploys()
              .deployStepped(
                  task, new DeployStep.Opened(List.of(Deployment.Target.of("p", "dev"))), 1_000);
      TaskState conflicted =
          REDUCER
              .deploys()
              .deployStepped(
                  opened, new DeployStep.Conflicted("p", Deployment.Cause.REVERT), 1_000);
      TaskState seen =
          REDUCER
              .deploys()
              .deployStepped(
                  conflicted, new DeployStep.Seen(new Conflict.Progress(7, 0, "d")), 1_000);
      TaskState stalled =
          REDUCER.deploys().deployStepped(seen, new DeployStep.Told("7 paths unmerged"), 1_201_000);

      assertThat(DashboardLine.forTask(stalled, null, null, null).text())
          .isEqualTo("NEEDS YOU: the revert conflict stopped moving: 7 paths unmerged");
    }
  }

  @Nested
  class SessionReasonQuotes {
    @Test
    void showsNothingOfRunningSessionWhoseTurnEndedUntilJagtHasWokenIt() {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb ->
                  wb.session(
                      Session.defaults()
                          .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 1_000, null))
                          .withQuietSince(2_000)
                          .withWindow(new Session.Window(Session.Window.State.RUNNING, 1, 0))))
              .build();

      assertThat(DashboardLine.forTask(task, null, null, null)).isEqualTo(DashboardLine.Line.NONE);
    }

    @Test
    void saysWhatToLookAtWhenNothingWasEverReported() {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", TaskStatus.NEW)
              .work(wb -> wb.session(Session.defaults().withQuietSince(1_000)))
              .build();

      assertThat(DashboardLine.forTask(task, null, null, null).text())
          .isEqualTo(
              "NEEDS YOU: session silent: the agent never reported — check that the CLI started");
    }

    @Test
    void quotesWhatTheSessionReportedEvenBeforeItsFirstStatus() {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", TaskStatus.NEW)
              .work(wb ->
                  wb.session(
                      Session.defaults()
                          .withHalt(
                              new Session.Halt(
                                  Session.Halt.Kind.GONE, 1_000, "waiting for input"))))
              .build();

      assertThat(DashboardLine.forTask(task, null, null, null).text())
          .isEqualTo("NEEDS YOU: session silent: the session ended: waiting for input");
    }

    @Test
    void fallsBackToGeneralSentenceWhereNoReasonWasRecorded() {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb -> wb.session(Session.defaults().withQuietSince(1_000)))
              .build();

      assertThat(DashboardLine.forTask(task, null, null, null).text())
          .isEqualTo("NEEDS YOU: session silent: nothing has moved in its session");
    }

    @Test
    void quotesTheQuestionRatherThanTheSilenceWhenTheAgentAskedBeforeItWentQuiet() {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.message("FE or BE decision").report(AgentReport.QUESTION))
              .work(wb -> wb.session(Session.defaults().withQuietSince(1_000)))
              .build();

      assertThat(DashboardLine.forTask(task, null, null, null).text())
          .isEqualTo("NEEDS INPUT: FE or BE decision");
    }

    @Test
    void stillSaysWhoIsWaitedOnWhenTheQuestionCarriesNoWordsOfItsOwn() {
      TaskState task =
          TaskStateBuilder.of("p", "/wt", TaskStatus.REVIEW_PENDING)
              .repos(List.of(TaskRepo.of("p", "/wt").withMrUrl("https://host/mr/441")))
              .standing(sb -> sb.report(AgentReport.QUESTION))
              .build();

      assertThat(DashboardLine.forTask(task, "https://host/mr/441", null, null).text())
          .isEqualTo("NEEDS INPUT: the agent is waiting on you");
    }

    @Test
    void notesWhyNoSessionStartsWhereCredentialFails() {
      TaskState task = TaskStateBuilder.of("p", "/wt", TaskStatus.NEW).build();

      DashboardLine.Line line =
          DashboardLine.forTask(task, null, "credential check 'npm' fails", null);

      assertThat(line.kind()).isEqualTo(DashboardLine.Kind.NOTE);
      assertThat(line.text()).contains("npm");
    }
  }
}
