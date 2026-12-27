package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.report.TestAgentStatusReportsBuilder.agentStatusReports;
import static dev.jagt.orchestrator.service.report.TestStalledTaskBuilder.stalledTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.flow.view.Refusal;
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
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgentStatusReportsLandedTest {

  private final ConfigService configService = mock(ConfigService.class);

  private final TaskState inProgress = aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build();

  @TempDir private Path root;

  private StateService state;
  private AgentStatusReports reports;

  @BeforeEach
  void wireReports() {
    state = TestStateServiceBuilder.stateService().withRoot(root).build();
    reports =
        agentStatusReports()
            .build(state, mock(LinkRefusals.class), mock(WorktreeChanges.class), configService);
  }

  @Test
  void logsTheMoveReportMadeWhereTheStatusChanged() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.NEW).build());
    when(configService.load()).thenReturn(ConfigFile.defaults());
    try (FakeLogCapture log = new FakeLogCapture(ReportLog.class)) {

      reports.report(TaskStatus.IN_PROGRESS, "started", "ABC-1");

      assertThat(log.events())
          .extracting(ILoggingEvent::getMessage)
          .containsExactly("agent status changed");
      assertThat(log.events().getFirst().getKeyValuePairs())
          .extracting(pair -> pair.key + "=" + pair.value)
          .contains("alias=a1", "status=IN_PROGRESS", "previous=NEW", "said=started");
    }
  }

  @Test
  void logsTheStopLiftedByNewReportNamingWhatStoppedTheTask() {
    state.putTask("ABC-1", stalledTask().build());
    when(configService.load()).thenReturn(ConfigFile.defaults());
    try (FakeLogCapture log = new FakeLogCapture(ReportLog.class)) {

      reports.report(
          new AgentStatusMessage(
              "CI_POLLING", "handed over", null, "https://gitlab/x/-/merge_requests/9", Map.of()),
          "ABC-1");

      assertThat(log.events())
          .filteredOn(event -> "stop lifted".equals(event.getMessage()))
          .singleElement()
          .satisfies(event ->
              assertThat(event.getKeyValuePairs())
                  .extracting(pair -> pair.key + "=" + pair.value)
                  .contains("task=ABC-1", "trigger=STALLED"));
    }
  }

  @Test
  void logsNoStopLiftedWhereTheReportLeavesTheTaskStopped() {
    state.putTask("ABC-1", stalledTask().build());
    when(configService.load()).thenReturn(ConfigFile.defaults());
    try (FakeLogCapture log = new FakeLogCapture(ReportLog.class)) {

      reports.report(
          new AgentStatusMessage(
              "CI_POLLING", "handed over", null, "https://gitlab/x/-/merge_requests/1", Map.of()),
          "ABC-1");

      assertThat(state.task("ABC-1").orElseThrow().work().stopped()).isTrue();
      assertThat(log.events()).extracting(ILoggingEvent::getMessage).doesNotContain("stop lifted");
    }
  }

  @Test
  void logsQuestionOnceWhenTheStatusStaysAndNothingWhenItIsRepeatedOrPlain() {
    state.putTask("ABC-1", inProgress);
    when(configService.load()).thenReturn(ConfigFile.defaults());
    try (FakeLogCapture log = new FakeLogCapture(ReportLog.class)) {

      reports.report(
          new AgentStatusMessage("IN_PROGRESS", "working", null, null, Map.of()), "ABC-1");
      reports.report(
          new AgentStatusMessage("IN_PROGRESS", "which cache", "question", null, Map.of()),
          "ABC-1");
      reports.report(
          new AgentStatusMessage("IN_PROGRESS", "which cache", "question", null, Map.of()),
          "ABC-1");

      assertThat(log.events()).extracting(ILoggingEvent::getMessage).containsExactly("agent asked");
    }
  }

  @Test
  void logsLineHeldOffTheCardButNotQuestionAskedAgainWhileHeld() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.REVERTED).build());
    state.putTask(
        "ABC-2",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVERTED)
            .standing(sb -> sb.report(AgentReport.QUESTION))
            .ticket(tb -> tb.alias("a2"))
            .build());
    when(configService.load()).thenReturn(ConfigFile.defaults());
    try (FakeLogCapture log = new FakeLogCapture(ReportLog.class)) {

      reports.report(
          new AgentStatusMessage("IN_PROGRESS", "back at it", null, null, Map.of()), "ABC-1");
      reports.report(
          new AgentStatusMessage("IN_PROGRESS", "which one", "question", null, Map.of()), "ABC-2");

      assertThat(log.events())
          .extracting(ILoggingEvent::getMessage)
          .containsExactly("agent line held off the card");
      assertThat(log.events().getFirst().getKeyValuePairs())
          .extracting(pair -> pair.key + "=" + pair.value)
          .contains("task=ABC-1");
    }
  }

  @Test
  void answersReportOnVanishedTaskAsFactNotFieldToFix() {
    when(configService.load()).thenReturn(ConfigFile.defaults());

    assertThatThrownBy(() -> reports.report(TaskStatus.IN_PROGRESS, "working", "ABC-9"))
        .isInstanceOfSatisfying(
            Refusal.class,
            refusal -> assertThat(refusal.code()).isEqualTo(Refusal.Code.NO_SUCH_TASK));
  }
}
