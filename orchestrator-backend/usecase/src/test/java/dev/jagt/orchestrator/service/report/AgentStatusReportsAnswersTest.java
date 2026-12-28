package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
import static dev.jagt.orchestrator.service.report.TestAgentStatusReportsBuilder.agentStatusReports;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.review.ArbiterConfig;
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
import dev.jagt.orchestrator.task.review.Untaken;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgentStatusReportsAnswersTest {

  private final ConfigService configService = mock(ConfigService.class);

  private final ConfigFile verifying =
      ConfigFile.defaults()
          .withProjects(
              Map.of(
                  "proj", projectConfig().withVerifyCommand(List.of("./gradlew", "test")).build()));

  private final TaskState inProgress = aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build();

  private final ArbiterConfig actMaster =
      new ArbiterConfig(
          "act", null, null, List.of("scope", "plan", "replan", "deploy", "revert"), null);

  @TempDir private Path root;

  private StateService state;
  private AgentStatusReports reports;

  @BeforeEach
  void wireReports() {
    state = TestStateServiceBuilder.stateService().withRoot(root).build();
    when(configService.project("proj")).thenReturn(projectConfig().build());
    reports =
        agentStatusReports()
            .build(state, mock(LinkRefusals.class), mock(WorktreeChanges.class), configService);
  }

  @Test
  void tellsTheSessionItsHandBackIsWaitingOnVerificationRatherThanOnTheHuman() {
    state.putTask("ABC-1", inProgress);
    when(configService.load()).thenReturn(verifying);

    String answer = reports.report(TaskStatus.REVIEW_PENDING, "done", "ABC-1");

    assertThat(answer).contains("VERIFYING");
  }

  @Test
  @Tag("scenario:task-flow/a-verification-run")
  void tellsTheSessionItsShipFromWorkWaitsOnVerificationBeforeAnyPush() {
    state.putTask("ABC-1", inProgress);
    when(configService.load()).thenReturn(verifying);

    String answer = reports.report(TaskStatus.SHIPPING, "pushed", "ABC-1");

    assertThat(answer)
        .startsWith(
            "Task ABC-1 -> VERIFYING: a push or request goes only after a passed verification run");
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
        new AgentStatusMessage("IN_PROGRESS", "answered the previous round", null, null, Map.of()),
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

    reports.report(new AgentStatusMessage("IN_PROGRESS", "working", null, null, Map.of()), "ABC-1");
    reports.report(TaskStatus.IN_PROGRESS, "working", "ABC-2");

    assertThat(state.task("ABC-1").orElseThrow().work().turnOrNone().open()).isFalse();
    assertThat(state.task("ABC-2").orElseThrow().work().turnOrNone().open()).isTrue();
  }
}
