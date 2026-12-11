package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.report.TestAgentStatusReportsBuilder.agentStatusReports;
import static dev.jagt.orchestrator.service.report.TestForeignRemoteTaskBuilder.foreignRemoteTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestStateServiceBuilder;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.session.LinkRefusals;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgentStatusReportsForeignTest {

  private final WorktreeChanges worktreeChanges = mock(WorktreeChanges.class);
  private final ConfigService configService = mock(ConfigService.class);

  @TempDir private Path root;

  private StateService state;
  private AgentStatusReports reports;

  @BeforeEach
  void wireReports() {
    state = TestStateServiceBuilder.stateService().withRoot(root).build();
    reports =
        agentStatusReports().build(state, mock(LinkRefusals.class), worktreeChanges, configService);
  }

  @Test
  void leavesTheStatusAndRecordsNoRoundWhenTheOnlyLinkIsForeign() {
    state.putTask("ABC-1", foreignRemoteTask().build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(
        new AgentStatusMessage(
            "CI_POLLING", "shipped", null, "https://host/other/proj/-/merge_requests/9", Map.of()),
        "ABC-1");

    TaskState reported = state.task("ABC-1").orElseThrow();
    assertThat(reported.standing().status()).isEqualTo(TaskStatus.IN_PROGRESS);
    assertThat(reported.placement().mrUrl()).isNull();
    assertThat(reported.round().mrCreatedAt()).isZero();
  }

  @Test
  void putsForeignLinkOnTheBoardsHeadWhenThePathIntoReportsIsNotSessions() {
    state.putTask("ABC-1", foreignRemoteTask().build());
    when(configService.load()).thenReturn(ConfigFile.defaults());
    ReachLedger reach = new ReachLedger();
    AgentStatusReports reports =
        agentStatusReports()
            .build(
                state,
                new LinkRefusals(
                    reach,
                    (_, _) -> {
                      throw new AssertionError("no session to tell");
                    },
                    state),
                worktreeChanges,
                configService);

    reports.report(
        new AgentStatusMessage(
            "CI_POLLING", "shipped", null, "https://host/other/proj/-/merge_requests/9", Map.of()),
        "ABC-1");

    assertThat(reach.standing())
        .extracting(ReachLost::said)
        .containsExactly("a1 proj: request is not under team/proj");
  }

  @Test
  void refusesShipWhoseOnlyLinkIsForeignFromTaskThatCannotHoldItsStatus() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW)
            .repos(List.of(new TaskRepo("proj", "/wt", "git@host:team/proj.git", null)))
            .ticket(tb -> tb.alias("a1"))
            .build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    assertThatThrownBy(() ->
            reports.report(
                new AgentStatusMessage(
                    "CI_POLLING",
                    "shipped",
                    null,
                    "https://host/other/proj/-/merge_requests/9",
                    Map.of()),
                "ABC-1"))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("not under the repository's remote");
  }

  @Test
  void dropsOnlyTheForeignLinkOfShipAndRecordsTheGoodOne() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .repos(
                List.of(
                    new TaskRepo("proj", "/wt", "git@host:team/proj.git", null),
                    new TaskRepo("web", "/wt-web", "git@host:team/web.git", null)))
            .ticket(tb -> tb.alias("a1"))
            .build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(
        new AgentStatusMessage(
            "CI_POLLING",
            "shipped",
            null,
            null,
            Map.of(
                "proj",
                "https://host/other/proj/-/merge_requests/9",
                "web",
                "https://host/team/web/-/merge_requests/3")),
        "ABC-1");

    TaskState reported = state.task("ABC-1").orElseThrow();
    assertThat(reported.standing().status()).isEqualTo(TaskStatus.CI_POLLING);
    assertThat(reported.placement().reviewRequestOf("proj")).isEmpty();
    assertThat(reported.placement().reviewRequestOf("web"))
        .contains("https://host/team/web/-/merge_requests/3");
    assertThat(reported.round().mrCreatedAt()).isPositive();
  }
}
