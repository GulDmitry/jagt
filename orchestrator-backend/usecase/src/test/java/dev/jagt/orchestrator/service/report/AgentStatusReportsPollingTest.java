package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.report.TestAgentStatusReportsBuilder.agentStatusReports;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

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
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AgentStatusReportsPollingTest {

  private final TaskState inProgress = aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build();

  private final ConfigService configService = mock(ConfigService.class);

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

  @ParameterizedTest
  @ValueSource(strings = {"branch pushed", "pushed, see the http docs for the request"})
  void refusesToSayTaskIsWaitingOnChecksWithoutNamingTheRequest(String message) {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.REVIEW_PENDING).build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    assertThatThrownBy(() -> reports.report(TaskStatus.CI_POLLING, message, "ABC-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("required with CI_POLLING");
  }

  @Test
  void letsTaskSayItIsWaitingOnTheChecksOnceItNamesTheRequest() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.REVIEW_PENDING).build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(
        TaskStatus.CI_POLLING, "MR: https://gitlab.example/g/p/-/merge_requests/1", "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.CI_POLLING);
  }

  @Test
  void refusesTheStatusEvenForTaskThatAlreadyCarriesRequestLink() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED)
            .repos(
                List.of(
                    TaskRepo.of("proj", "/wt")
                        .withMrUrl("https://gitlab.example/g/p/-/merge_requests/1")))
            .ticket(tb -> tb.alias("a1"))
            .build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    assertThatThrownBy(
            () -> reports.report(TaskStatus.CI_POLLING, "waiting for the pipeline", "ABC-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("required with CI_POLLING");
  }

  @Test
  void keepsTheWholeRequestLinkWhenTheMessageIsTooLongForOneDashboardLine() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.REVIEW_PENDING).build());
    String link = "https://gitlab.example/group/subgroup/team/project/-/merge_requests/1234567";
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(TaskStatus.CI_POLLING, "pipeline queued after the push — MR: " + link, "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().placement().mrUrl()).isEqualTo(link);
  }

  @Test
  void stampsThePollingWindowWhenRequestIsFirstLinked() {
    state.putTask("ABC-1", inProgress);
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(TaskStatus.CI_POLLING, "MR: http://mr/1", "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().round().mrCreatedAt()).isPositive();
  }

  @Test
  void startsFreshPollingWindowForEachRoundHandedBackOnTheSameRequest() {
    long lastRound = new FakeClock().millis() - Duration.ofHours(25).toMillis();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_FAILED)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .ticket(tb -> tb.alias("a1"))
            .round(rb -> rb.mrCreatedAt(lastRound).lastPolledAt(lastRound))
            .build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(TaskStatus.CI_POLLING, "MR: http://mr/1", "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().round().mrCreatedAt()).isGreaterThan(lastRound);
  }

  @Test
  void startsFreshWindowWhenTheAgentNamesAnotherRequestWithoutLeavingCiPolling() {
    long lastRound = new FakeClock().millis() - Duration.ofHours(25).toMillis();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .ticket(tb -> tb.alias("a1"))
            .round(rb -> rb.mrCreatedAt(lastRound))
            .build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(TaskStatus.CI_POLLING, "MR: http://mr/2", "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().round().mrCreatedAt()).isGreaterThan(lastRound);
  }

  @Test
  void liftsStopCountedOnTheRequestTheSessionReportsAnotherOneInPlaceOf() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .ticket(tb -> tb.alias("a1"))
            .work(wb ->
                wb.stop(
                    new TaskStop(
                        TaskStop.Trigger.SHIPS, 1_000, "4 ships", "http://mr/1", null, null)))
            .build());
    when(configService.load()).thenReturn(ConfigFile.defaults());

    reports.report(TaskStatus.CI_POLLING, "MR: http://mr/2", "ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().work().stopped()).isFalse();
  }
}
