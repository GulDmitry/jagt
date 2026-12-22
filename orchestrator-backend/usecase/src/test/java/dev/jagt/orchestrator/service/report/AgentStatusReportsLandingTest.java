package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
import static dev.jagt.orchestrator.service.report.TestAgentStatusReportsBuilder.agentStatusReports;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestStateServiceBuilder;
import dev.jagt.orchestrator.service.session.LinkRefusals;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgentStatusReportsLandingTest {

  private final ConfigService configService = mock(ConfigService.class);

  @TempDir private Path root;

  @Test
  void reportsAnErrorWhenVerdictJagtMeasuredDoesNotLand() {
    StateService state = TestStateServiceBuilder.stateService().withRoot(root).build();
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.REVERTED).build());
    when(configService.load()).thenReturn(ConfigFile.defaults());
    when(configService.project("proj")).thenReturn(projectConfig().build());
    AgentStatusReports reports =
        agentStatusReports()
            .build(state, mock(LinkRefusals.class), mock(WorktreeChanges.class), configService);
    try (FakeLogCapture log = new FakeLogCapture(AgentStatusReports.class)) {

      reports.verified(true, "verified", "ABC-1");

      assertThat(log.events())
          .filteredOn(event -> "verdict not landed".equals(event.getMessage()))
          .extracting(ILoggingEvent::getLevel)
          .containsExactly(Level.ERROR);
    }
  }

  @Test
  void tellsTheSessionWhereItsReportLandedInTheStateItWasWrittenTo() {
    StateService state = TestStateServiceBuilder.stateService().withRoot(root).build();
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.REVERTED).build());
    StateService staleView = spy(state);
    doReturn(Optional.of(aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build()))
        .when(staleView)
        .task("ABC-1");
    when(configService.load()).thenReturn(ConfigFile.defaults());
    when(configService.project("proj")).thenReturn(projectConfig().build());
    AgentStatusReports reports =
        agentStatusReports()
            .build(staleView, mock(LinkRefusals.class), mock(WorktreeChanges.class), configService);

    String answer = reports.report(TaskStatus.REVIEW_PENDING, "done", "ABC-1");

    assertThat(answer)
        .startsWith("Task ABC-1 stays REVERTED")
        .endsWith("Your line was recorded (done)");
  }
}
