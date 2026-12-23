package dev.jagt.orchestrator.task;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class TaskStateChecksTest {

  @Test
  void keepsWhatTheHostSaidAboutTheChecksWhenTheTaskGoesOnMoving() {
    TaskState red =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .build()
            .withChecks(c -> c.withChecksRead("failed", null));

    TaskState reported = red.withStatus(TaskStatus.CI_FAILED, "build broken", 2_000);

    assertThat(reported.checks().pipelineStatus()).isEqualTo("failed");
  }

  @Test
  void keepsTheChecksFlaggedUnreadInFileWrittenBeforeTheReadsWereKept() {
    TaskState legacy =
        new JsonMapper()
            .readValue(
                """
                {"project":"demo","worktreePath":"/wt","status":"CI_POLLING","lastActiveTimestamp":5,
                 "mrCreatedAt":0,"lastPolledAt":0,"pipelineStatus":"failed","pipelineUnread":true}\
                """,
                TaskState.class);

    assertThat(legacy.checks().unread()).isTrue();
  }

  @Test
  void keepsOnlyTheReadsRunningThatCanStopTheTask() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .build()
            .withChecks(c -> c.withChecksUnread(new ChecksUnread(1_000, "a")))
            .withChecks(c -> c.withChecksUnread(new ChecksUnread(2_000, "b")))
            .withChecks(c -> c.withChecksUnread(new ChecksUnread(3_000, "c")))
            .withChecks(c -> c.withChecksUnread(new ChecksUnread(4_000, "d")));

    assertThat(task.checks().checksUnread())
        .containsExactly(
            new ChecksUnread(2_000, "b"),
            new ChecksUnread(3_000, "c"),
            new ChecksUnread(4_000, "d"));
  }

  @Test
  void forgetsTheReadsRunningThatCouldNotListTheChecksOnceOneDid() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .build()
            .withChecks(
                c -> c.withChecksUnread(new ChecksUnread(1_000, "list_pipelines: 403 Forbidden")));

    TaskState read = task.withChecks(c -> c.withChecksRead("success", null));

    assertThat(read.checks().checksUnread()).isEmpty();
  }

  @Test
  void reportsTheChecksUnreadOnlyWhileReadRunningCouldNotListThem() {
    TaskState clear = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState unread =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withChecks(
                c -> c.toBuilder().checksUnread(List.of(new ChecksUnread(1, "403"))).build());

    assertThat(clear.checks().unread()).isFalse();
    assertThat(unread.checks().unread()).isTrue();
  }

  @Test
  void readsChecksAndApprovalAsUnknownWhenTheHeadMovedOffTheCommitTheyWereReadOn() {
    TaskState read =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .build()
            .withChecks(c -> c.withHead("aaa"))
            .withChecks(c -> c.withChecksRead("failed", "aaa"))
            .withRound(r -> r.withApproved(true));

    TaskState pushed = read.withChecks(c -> c.withHead("bbb"));

    assertThat(pushed.checks().read()).isNull();
    assertThat(pushed.checks().approvedRead(pushed.round().approved())).isNull();
  }

  @Test
  void keepsChecksWhenTheHeadIsStillTheCommitTheyWereReadOn() {
    TaskState read =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .build()
            .withChecks(c -> c.withHead("aaa"))
            .withChecks(c -> c.withChecksRead("failed", "aaa"))
            .withRound(r -> r.withApproved(true));

    assertThat(read.withChecks(c -> c.withHead("aaa")).checks().read()).isEqualTo("failed");
    assertThat(
            read.withChecks(c -> c.withHead("aaa"))
                .checks()
                .approvedRead(read.withChecks(c -> c.withHead("aaa")).round().approved()))
        .isTrue();
  }

  @Test
  void readsChecksAsUnknownWhenStoredReadNamesNoCommitOnceHeadIsKnown() {
    TaskState legacy =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .build()
            .withChecks(c -> c.toBuilder().pipelineStatus("failed").build());

    assertThat(legacy.withChecks(c -> c.withHead("aaa")).checks().read()).isNull();
  }

  @Test
  void keepsTheChecksNobodyRanThroughTheStateFile() {
    TaskState task =
        new JsonMapper()
            .readValue(
                """
                {"project":"demo","worktreePath":"/wt","status":"CI_POLLING","lastActiveTimestamp":5,
                 "mrCreatedAt":0,"lastPolledAt":0,"unverified":["lint","sonar"]}\
                """,
                TaskState.class);

    assertThat(task.checks().unverified()).containsExactly("lint", "sonar");
  }

  @Test
  void setsClearsAndLeavesTheChecksNobodyRanAsTheReportSays() {
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build();

    assertThat(task.withChecks(c -> c.withUnverified(List.of("lint"))).checks().unverified())
        .containsExactly("lint");
    assertThat(
            task.withChecks(c -> c.withUnverified(List.of("lint")))
                .withChecks(c -> c.withUnverified(null))
                .checks()
                .unverified())
        .containsExactly("lint");
    assertThat(
            task.withChecks(c -> c.withUnverified(List.of("lint")))
                .withChecks(c -> c.withUnverified(List.of()))
                .checks()
                .unverified())
        .isEmpty();
  }
}
