package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.report.TestAgentStatusReportsBuilder.agentStatusReports;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.protocol.Blocked;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestStateServiceBuilder;
import dev.jagt.orchestrator.service.session.LinkRefusals;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgentStatusReportsProjectTest {

  private final ConfigService configService = mock(ConfigService.class);

  private final TaskState inProgress = aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build();

  private final ConfigFile projOnly =
      ConfigFile.defaults()
          .withProjects(
              Map.of(
                  "proj",
                  new dev.jagt.orchestrator.task.repo.ProjectConfig(
                      "/repo", "origin/main", "dev", List.of())));

  private final ConfigFile withRegistry =
      projOnly.withProjects(
          Map.of(
              "proj",
              new dev.jagt.orchestrator.task.repo.ProjectConfig(
                  "/repo", "origin/main", "dev", List.of()),
              "registry",
              new dev.jagt.orchestrator.task.repo.ProjectConfig(
                  "/reg", "origin/main", "dev", List.of())));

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
  void recordsTheProjectQuestionNeedsOnTheTask() {
    state.putTask("ABC-1", inProgress);
    when(configService.load()).thenReturn(withRegistry);

    reports.report(
        new AgentStatusMessage(
            "IN_PROGRESS",
            "needs the registry",
            "question",
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            new Blocked("registry", null),
            null,
            Map.of()),
        "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().work().repoRequest()).isEqualTo("registry");
  }

  @Test
  void refusesProjectNoConfigurationHasAndRecordsNothing() {
    state.putTask("ABC-1", inProgress);
    when(configService.load()).thenReturn(projOnly);

    AgentStatusMessage ghost =
        new AgentStatusMessage(
            "IN_PROGRESS",
            "needs it",
            "question",
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            new Blocked("ghost", null),
            null,
            Map.of());

    assertThatThrownBy(() -> reports.report(ghost, "ABC-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("needsProject")
        .hasMessageContaining("[proj]");
    assertThat(state.task("ABC-1").orElseThrow().work().repoRequest()).isNull();
  }

  @Test
  void dropsTheRequestWhenTheSessionReportsAnythingElse() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .ticket(tb -> tb.alias("a1"))
            .work(wb -> wb.repoRequest("registry"))
            .build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(TaskStatus.IN_PROGRESS, "back to work", "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().work().repoRequest()).isNull();
  }

  @Test
  void recordsTheJudgementsReportCarriesOnTheTask() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(
        new AgentStatusMessage(
            "IN_PROGRESS",
            "working",
            null,
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            Blocked.none(),
            null,
            Map.of("visualize", "no — config-only change")),
        "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().gate().switches())
        .containsExactly(Map.entry("visualize", "no — config-only change"));
  }
}
