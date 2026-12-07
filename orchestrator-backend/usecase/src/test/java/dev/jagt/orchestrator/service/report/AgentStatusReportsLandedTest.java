package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.report.TestAgentStatusReportsBuilder.agentStatusReports;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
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
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgentStatusReportsLandedTest {

  private final ConfigService configService = mock(ConfigService.class);

  private final TaskState inProgress =
      TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS).alias("a1").build();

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
    state.putTask("ABC-1", TaskState.builder("proj", "/wt", TaskStatus.NEW).alias("a1").build());
    when(configService.load()).thenReturn(ConfigFile.defaults());
    try (FakeLogCapture log = new FakeLogCapture(ReportLog.class)) {

      reports.report(TaskStatus.IN_PROGRESS, "started", "ABC-1");

      assertThat(log.events())
          .extracting(ILoggingEvent::getMessage)
          .containsExactly("agent status changed");
      assertThat(log.events().getFirst().getKeyValuePairs())
          .extracting(pair -> pair.key + "=" + pair.value)
          .contains("status=IN_PROGRESS", "previous=NEW", "said=started");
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
    state.putTask(
        "ABC-1", TaskState.builder("proj", "/wt", TaskStatus.REVERTED).alias("a1").build());
    state.putTask(
        "ABC-2",
        TaskState.builder("proj", "/wt", TaskStatus.REVERTED)
            .alias("a2")
            .report(AgentReport.QUESTION)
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
  void reportsAnErrorWhenVerdictJagtMeasuredDoesNotLand() {
    state.putTask(
        "ABC-1", TaskState.builder("proj", "/wt", TaskStatus.REVERTED).alias("a1").build());
    when(configService.load()).thenReturn(ConfigFile.defaults());
    try (FakeLogCapture log = new FakeLogCapture(AgentStatusReports.class)) {

      reports.verified(true, "verified", "ABC-1");

      assertThat(log.events())
          .filteredOn(event -> "verdict not landed".equals(event.getMessage()))
          .extracting(ILoggingEvent::getLevel)
          .containsExactly(Level.ERROR);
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

  @Test
  void tellsTheSessionWhereItsReportLandedInTheStateItWasWrittenTo() {
    state.putTask(
        "ABC-1", TaskState.builder("proj", "/wt", TaskStatus.REVERTED).alias("a1").build());
    StateService staleView = spy(state);
    doReturn(
            Optional.of(
                TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS).alias("a1").build()))
        .when(staleView)
        .task("ABC-1");
    when(configService.load()).thenReturn(ConfigFile.defaults());
    AgentStatusReports reports =
        agentStatusReports()
            .build(staleView, mock(LinkRefusals.class), mock(WorktreeChanges.class), configService);

    String answer = reports.report(TaskStatus.REVIEW_PENDING, "done", "ABC-1");

    assertThat(answer)
        .startsWith("Task ABC-1 stays REVERTED")
        .endsWith("Your line was recorded (done)");
  }
}
