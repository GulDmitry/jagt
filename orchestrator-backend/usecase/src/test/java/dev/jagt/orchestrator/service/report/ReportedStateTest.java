package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.report.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.service.report.TestHandBackBuilder.handBack;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.protocol.Blocked;
import dev.jagt.orchestrator.protocol.Reported;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestStateServiceBuilder;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.Untaken;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReportedStateTest {

  @TempDir private Path root;

  private ReportedState shaped;

  private final TaskState waiting =
      aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS)
          .build()
          .withRound(r -> r.withUntaken(new Untaken("1a2b3c4d5e6f", List.of(), "take the round")));

  private final Reported tookTheRound =
      new Reported(
          TaskStatus.IN_PROGRESS,
          AgentReport.PLAIN,
          "took round 1a2b3c4d",
          null,
          Map.of(),
          false,
          new Blocked(null, null),
          Map.of());

  @BeforeEach
  void wireShaped() {
    StateService state = TestStateServiceBuilder.stateService().withRoot(root).build();
    shaped =
        new ReportedState(
            state,
            flowReports().build(state),
            handBack().build(mock(WorktreeChanges.class), mock(ConfigService.class)));
  }

  @Test
  void endsTheUntakenRoundWhereTheClosingReportNamesIt() {
    TaskState recorded =
        shaped.recorded(TaskStatus.IN_PROGRESS, waiting, null, Map.of(), tookTheRound, true);

    assertThat(recorded.round().untaken()).isNull();
  }

  @Test
  void keepsTheUntakenRoundWhereTheReportDoesNotCloseTheTurn() {
    TaskState recorded =
        shaped.recorded(TaskStatus.IN_PROGRESS, waiting, null, Map.of(), tookTheRound, false);

    assertThat(recorded.round().untaken()).isNotNull();
  }
}
