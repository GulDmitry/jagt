package dev.jagt.orchestrator.service.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.service.ConfigFile;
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

  @TempDir private Path root;
  private AgentStatusWorldModel world;

  @BeforeEach
  void wireReports() {
    world = AgentStatusWorldModel.of(root);
  }

  @Nested
  class Rounds {
    @Test
    void dropsThePreviousRoundsChecksVerdictWhenRoundGoesBackOutForReview() {
      world
          .state()
          .putTask(
              "ABC-1",
              TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_FAILED)
                  .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
                  .ticket(tb -> tb.alias("a1"))
                  .round(rb -> rb.mrCreatedAt(12_345L))
                  .build()
                  .withChecks(c -> c.toBuilder().pipelineStatus("failed").build()));
      when(world.configService().load()).thenReturn(ConfigFile.defaults());

      world.reports().report(TaskStatus.CI_POLLING, "MR: http://mr/1", "ABC-1");

      assertThat(world.state().task("ABC-1").orElseThrow().checks().pipelineStatus()).isNull();
    }

    @Test
    void keepsTheRecordedApprovalAndChecksWhenTheSessionReportsAgainOnTheSameCommit() {
      world
          .state()
          .putTask(
              "ABC-1",
              TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
                  .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
                  .ticket(tb -> tb.alias("a1"))
                  .round(rb -> rb.approved(true))
                  .build()
                  .withChecks(c -> c.withChecksRead("success", "proj=aaa").withHead("proj=aaa")));
      when(world.configService().load()).thenReturn(ConfigFile.defaults());
      when(world.worktreeChanges().pushedTips(any())).thenReturn("proj=aaa");

      world.reports().report(TaskStatus.CI_POLLING, "MR: http://mr/1", "ABC-1");

      assertThat(
              world
                  .state()
                  .task("ABC-1")
                  .orElseThrow()
                  .checks()
                  .approvedRead(world.state().task("ABC-1").orElseThrow().round().approved()))
          .isTrue();
      assertThat(world.state().task("ABC-1").orElseThrow().checks().read()).isEqualTo("success");
    }

    @Test
    void hidesTheRecordedChecksWhenTheSessionReportsAgainAfterPushingAnotherCommit() {
      world
          .state()
          .putTask(
              "ABC-1",
              TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
                  .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
                  .ticket(tb -> tb.alias("a1"))
                  .round(rb -> rb.approved(true))
                  .build()
                  .withChecks(c -> c.withChecksRead("failed", "proj=aaa").withHead("proj=aaa")));
      when(world.configService().load()).thenReturn(ConfigFile.defaults());
      when(world.worktreeChanges().pushedTips(any())).thenReturn("proj=bbb");

      world.reports().report(TaskStatus.CI_POLLING, "MR: http://mr/1", "ABC-1");

      assertThat(world.state().task("ABC-1").orElseThrow().checks().read()).isNull();
      assertThat(
              world
                  .state()
                  .task("ABC-1")
                  .orElseThrow()
                  .checks()
                  .approvedRead(world.state().task("ABC-1").orElseThrow().round().approved()))
          .isNull();
    }

    @Test
    void keepsTheNewerHeadWhenAnotherReadSawItWhileTheSessionsTipsWereBeingRead() {
      TaskState reported =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
              .ticket(tb -> tb.alias("a1"))
              .build()
              .withChecks(c -> c.withHead("proj=aaa"));
      world.state().putTask("ABC-1", reported);
      when(world.configService().load()).thenReturn(ConfigFile.defaults());
      when(world.worktreeChanges().pushedTips(any()))
          .thenAnswer(_ -> {
            world.state().putTask("ABC-1", reported.withChecks(c -> c.withHead("proj=ccc")));
            return "proj=bbb";
          });

      world.reports().report(TaskStatus.CI_POLLING, "MR: http://mr/1", "ABC-1");

      assertThat(world.state().task("ABC-1").orElseThrow().checks().headTip())
          .isEqualTo("proj=ccc");
    }

    @Test
    void keepsThePollingWindowWhileTheAgentRepeatsThatItIsWaitingOnTheSameChecks() {
      world
          .state()
          .putTask(
              "ABC-1",
              TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
                  .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
                  .ticket(tb -> tb.alias("a1"))
                  .round(rb -> rb.mrCreatedAt(12_345L))
                  .build());
      when(world.configService().load()).thenReturn(ConfigFile.defaults());

      world.reports().report(TaskStatus.CI_POLLING, "MR: http://mr/1", "ABC-1");

      assertThat(world.state().task("ABC-1").orElseThrow().round().mrCreatedAt())
          .isEqualTo(12_345L);
    }

    @Test
    void refusesToPullTaskTheReviewHasPassedBackIntoWaitingOnChecks() {
      world
          .state()
          .putTask(
              "ABC-1",
              TaskStateBuilder.of("proj", root.toString(), TaskStatus.APPROVED)
                  .repos(
                      List.of(TaskRepo.of("proj", root.toString()).withMrUrl("https://host/mr/1")))
                  .ticket(tb -> tb.alias("a1"))
                  .build());
      when(world.configService().load()).thenReturn(ConfigFile.defaults());

      assertThatThrownBy(() ->
              world
                  .reports()
                  .report(TaskStatus.CI_POLLING, "review request: https://host/mr/1", "ABC-1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("already APPROVED");
      assertThat(world.state().task("ABC-1"))
          .get()
          .extracting(taskState -> taskState.standing().status())
          .isEqualTo(TaskStatus.APPROVED);
    }

    @Test
    void keepsThePollingWindowWhileTheAgentRepeatsEveryRepositorysRequest() {
      world
          .state()
          .putTask(
              "ABC-1",
              TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
                  .repos(
                      List.of(
                          new TaskRepo(
                              "proj", "/wt", "git@host:proj.git", "https://host/proj/mr/9"),
                          new TaskRepo(
                              "web", "/wt-web", "git@host:web.git", "https://host/web/mr/3")))
                  .ticket(tb -> tb.alias("a1"))
                  .round(rb -> rb.mrCreatedAt(1_000L).lastPolledAt(9_000L))
                  .build());
      when(world.configService().load()).thenReturn(ConfigFile.defaults());

      world
          .reports()
          .report(
              new AgentStatusMessage(
                  "CI_POLLING",
                  "still waiting",
                  null,
                  null,
                  Map.of("proj", "https://host/proj/mr/9", "web", "https://host/web/mr/3")),
              "ABC-1");

      TaskState reported = world.state().task("ABC-1").orElseThrow();
      assertThat(reported.round().mrCreatedAt()).isEqualTo(1_000L);
      assertThat(reported.round().lastPolledAt()).isEqualTo(9_000L);
    }
  }
}
