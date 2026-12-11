package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.report.TestAgentStatusReportsBuilder.agentStatusReports;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgentStatusReportsRequestsTest {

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
  void storesTheRequestLinkTheAgentPutInItsStatusMessage() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.REVIEW_PENDING).build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(TaskStatus.CI_POLLING, "MR: https://gitlab/x/-/merge_requests/9", "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().placement().mrUrl())
        .isEqualTo("https://gitlab/x/-/merge_requests/9");
  }

  @Test
  void takesTheRequestLinkFromTheArgumentRatherThanFromTheProse() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.REVIEW_PENDING).build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(
        new AgentStatusMessage(
            "CI_POLLING", "handed over", null, "https://gitlab/x/-/merge_requests/9", Map.of()),
        "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().placement().mrUrl())
        .isEqualTo("https://gitlab/x/-/merge_requests/9");
  }

  @Test
  void linksEveryRepositoryToItsOwnRequestAndRecordsOneRound() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .repos(
                List.of(
                    new TaskRepo("proj", "/wt", "git@host:proj.git", null),
                    new TaskRepo("web", "/wt-web", "git@host:web.git", null)))
            .ticket(tb -> tb.alias("a1"))
            .build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(
        new AgentStatusMessage(
            "CI_POLLING",
            "requests up",
            null,
            null,
            Map.of(
                "proj",
                "https://host/proj/-/merge_requests/9",
                "web",
                "https://host/web/-/merge_requests/3")),
        "ABC-1");

    TaskState reported = state.task("ABC-1").orElseThrow();
    assertThat(reported.repos())
        .extracting(TaskRepo::mrUrl)
        .containsExactly(
            "https://host/proj/-/merge_requests/9", "https://host/web/-/merge_requests/3");
    assertThat(reported.standing().history())
        .extracting(StatusChange::status)
        .containsOnlyOnce(TaskStatus.CI_POLLING);
  }

  @Test
  void refusesRequestReportedUnderProjectTheTaskDoesNotHold() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.REVIEW_PENDING).build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    assertThatThrownBy(() ->
            reports.report(
                new AgentStatusMessage(
                    "CI_POLLING",
                    "requests up",
                    null,
                    null,
                    Map.of("frontend", "https://host/x/-/merge_requests/9")),
                "ABC-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("project 'frontend' is not on this task")
        .hasMessageContaining("proj");
  }

  @Test
  void armsFreshRoundWhenSecondRepositoryFinallyOpensItsRequest() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .repos(
                List.of(
                    new TaskRepo("proj", "/wt", "git@host:proj.git", "https://host/proj/mr/9"),
                    new TaskRepo("web", "/wt-web", "git@host:web.git", null)))
            .ticket(tb -> tb.alias("a1"))
            .round(rb -> rb.mrCreatedAt(1_000L).lastPolledAt(9_000L))
            .build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(
        new AgentStatusMessage(
            "CI_POLLING",
            "web is up too",
            null,
            null,
            Map.of("proj", "https://host/proj/mr/9", "web", "https://host/web/mr/3")),
        "ABC-1");

    TaskState reported = state.task("ABC-1").orElseThrow();
    assertThat(reported.placement().reviewRequestOf("web")).contains("https://host/web/mr/3");
    assertThat(reported.round().mrCreatedAt()).isGreaterThan(1_000L);
    assertThat(reported.round().lastPolledAt()).isZero();
  }
}
