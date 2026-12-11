package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.report.TestAgentStatusReportsBuilder.agentStatusReports;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgentStatusReportsRoundsTest {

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

  @Nested
  class Rounds {
    @Test
    void dropsThePreviousRoundsChecksVerdictWhenRoundGoesBackOutForReview() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_FAILED)
              .mrUrl("http://mr/1")
              .ticket(tb -> tb.alias("a1"))
              .round(rb -> rb.mrCreatedAt(12_345L))
              .checks(cb -> cb.pipelineStatus("failed"))
              .build());
      when(configService.load()).thenReturn(ConfigFile.defaults());

      reports.report(TaskStatus.CI_POLLING, "MR: http://mr/1", "ABC-1");

      assertThat(state.task("ABC-1").orElseThrow().checks().pipelineStatus()).isNull();
    }

    @Test
    void keepsTheRecordedApprovalAndChecksWhenTheSessionReportsAgainOnTheSameCommit() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .mrUrl("http://mr/1")
              .ticket(tb -> tb.alias("a1"))
              .round(rb -> rb.approved(true))
              .checks(cb -> cb.headTip("proj=aaa").checksTip("proj=aaa").pipelineStatus("success"))
              .build());
      when(configService.load()).thenReturn(ConfigFile.defaults());
      when(worktreeChanges.pushedTips(any())).thenReturn("proj=aaa");

      reports.report(TaskStatus.CI_POLLING, "MR: http://mr/1", "ABC-1");

      assertThat(
              state
                  .task("ABC-1")
                  .orElseThrow()
                  .checks()
                  .approvedRead(state.task("ABC-1").orElseThrow().round().approved()))
          .isTrue();
      assertThat(state.task("ABC-1").orElseThrow().checks().read()).isEqualTo("success");
    }

    @Test
    void hidesTheRecordedChecksWhenTheSessionReportsAgainAfterPushingAnotherCommit() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .mrUrl("http://mr/1")
              .ticket(tb -> tb.alias("a1"))
              .round(rb -> rb.approved(true))
              .checks(cb -> cb.headTip("proj=aaa").checksTip("proj=aaa").pipelineStatus("failed"))
              .build());
      when(configService.load()).thenReturn(ConfigFile.defaults());
      when(worktreeChanges.pushedTips(any())).thenReturn("proj=bbb");

      reports.report(TaskStatus.CI_POLLING, "MR: http://mr/1", "ABC-1");

      assertThat(state.task("ABC-1").orElseThrow().checks().read()).isNull();
      assertThat(
              state
                  .task("ABC-1")
                  .orElseThrow()
                  .checks()
                  .approvedRead(state.task("ABC-1").orElseThrow().round().approved()))
          .isNull();
    }

    @Test
    void keepsTheNewerHeadWhenAnotherReadSawItWhileTheSessionsTipsWereBeingRead() {
      TaskState reported =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .mrUrl("http://mr/1")
              .ticket(tb -> tb.alias("a1"))
              .checks(cb -> cb.headTip("proj=aaa"))
              .build();
      state.putTask("ABC-1", reported);
      when(configService.load()).thenReturn(ConfigFile.defaults());
      when(worktreeChanges.pushedTips(any()))
          .thenAnswer(_ -> {
            state.putTask("ABC-1", reported.withChecks(c -> c.withHead("proj=ccc")));
            return "proj=bbb";
          });

      reports.report(TaskStatus.CI_POLLING, "MR: http://mr/1", "ABC-1");

      assertThat(state.task("ABC-1").orElseThrow().checks().headTip()).isEqualTo("proj=ccc");
    }

    @Test
    void keepsThePollingWindowWhileTheAgentRepeatsThatItIsWaitingOnTheSameChecks() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .mrUrl("http://mr/1")
              .ticket(tb -> tb.alias("a1"))
              .round(rb -> rb.mrCreatedAt(12_345L))
              .build());
      when(configService.load()).thenReturn(ConfigFile.defaults());

      reports.report(TaskStatus.CI_POLLING, "MR: http://mr/1", "ABC-1");

      assertThat(state.task("ABC-1").orElseThrow().round().mrCreatedAt()).isEqualTo(12_345L);
    }

    @Test
    void refusesToPullTaskTheReviewHasPassedBackIntoWaitingOnChecks() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", root.toString(), TaskStatus.APPROVED)
              .mrUrl("https://host/mr/1")
              .ticket(tb -> tb.alias("a1"))
              .build());
      when(configService.load()).thenReturn(ConfigFile.defaults());

      assertThatThrownBy(() ->
              reports.report(TaskStatus.CI_POLLING, "review request: https://host/mr/1", "ABC-1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("already APPROVED");
      assertThat(state.task("ABC-1"))
          .get()
          .extracting(taskState -> taskState.standing().status())
          .isEqualTo(TaskStatus.APPROVED);
    }

    @Test
    void keepsThePollingWindowWhileTheAgentRepeatsEveryRepositorysRequest() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .repos(
                  List.of(
                      new TaskRepo("proj", "/wt", "git@host:proj.git", "https://host/proj/mr/9"),
                      new TaskRepo("web", "/wt-web", "git@host:web.git", "https://host/web/mr/3")))
              .ticket(tb -> tb.alias("a1"))
              .round(rb -> rb.mrCreatedAt(1_000L).lastPolledAt(9_000L))
              .build());
      when(configService.load()).thenReturn(ConfigFile.defaults());

      reports.report(
          new AgentStatusMessage(
              "CI_POLLING",
              "still waiting",
              null,
              null,
              Map.of("proj", "https://host/proj/mr/9", "web", "https://host/web/mr/3")),
          "ABC-1");

      TaskState reported = state.task("ABC-1").orElseThrow();
      assertThat(reported.round().mrCreatedAt()).isEqualTo(1_000L);
      assertThat(reported.round().lastPolledAt()).isEqualTo(9_000L);
    }
  }
}
