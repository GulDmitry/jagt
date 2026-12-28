package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterDecisionsTest {

  @Test
  void readsBackWhatWasRecordedAsDecidedWithoutItsTrailingBlankSpace(@TempDir Path worktree) {
    MasterDecisions decisions = new MasterDecisions(mock(WorktreeChanges.class));
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();

    decisions.record(task, "- keep v2 beside v3  ");

    assertThat(decisions.of(task)).isEqualTo("- keep v2 beside v3");
  }

  @Test
  void answersWrittenOnceTheDecisionIsRecorded(@TempDir Path worktree) {
    MasterDecisions decisions = new MasterDecisions(mock(WorktreeChanges.class));
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();

    Writing recorded = decisions.record(task, "- keep v2 beside v3");

    assertThat(recorded).isEqualTo(new Writing.Written());
  }

  @Test
  void answersGoneAndLogsNothingWhereDoneRemovedTheWorktree(@TempDir Path root) {
    Path removed = root.resolve("removed");
    MasterDecisions decisions = new MasterDecisions(mock(WorktreeChanges.class));
    TaskState task =
        TaskStateBuilder.of("proj", removed.toString(), TaskStatus.REVIEW_PENDING).build();
    try (FakeLogCapture log = new FakeLogCapture("dev.jagt.orchestrator.service.master")) {
      Writing recorded = decisions.record(task, "- keep v2 beside v3");

      assertThat(recorded).isEqualTo(new Writing.Gone(removed.toString()));
      assertThat(log.events()).isEmpty();
    }
  }

  @Test
  void keepsNoRoundsAndRecreatesNoWorktreeWhereDoneRemovedIt(@TempDir Path root) {
    Path removed = root.resolve("removed");
    MasterDecisions decisions = new MasterDecisions(mock(WorktreeChanges.class));
    TaskState task =
        TaskStateBuilder.of("proj", removed.toString(), TaskStatus.REVIEW_PENDING).build();

    decisions.returned(task, 1, List.of());

    assertThat(removed).doesNotExist();
  }

  @Test
  void readsNothingDecidedWhereNothingWasRecorded(@TempDir Path worktree) {
    MasterDecisions decisions = new MasterDecisions(mock(WorktreeChanges.class));
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();

    assertThat(decisions.of(task)).isEmpty();
  }

  @Test
  void quotesTheNewestSettledLinesWithTheCountOfOlderOnesFolded(@TempDir Path worktree)
      throws Exception {
    MasterDecisions decisions = new MasterDecisions(mock(WorktreeChanges.class));
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    for (int line = 1; line <= 42; line++) {
      decisions.record(task, "- decision " + line);
    }

    String quoted = decisions.of(task);

    assertThat(quoted)
        .startsWith("2 older of 42 settled lines folded\n- decision 3\n")
        .endsWith("\n- decision 42")
        .doesNotContain("- decision 2\n");
  }

  @Test
  void foldsNothingAtFortySettledLinesAndCountsNoBlankOne(@TempDir Path worktree) {
    MasterDecisions decisions = new MasterDecisions(mock(WorktreeChanges.class));
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    for (int line = 1; line <= 38; line++) {
      decisions.record(task, "- decision " + line);
    }
    decisions.record(task, "- decision 39\n\n- decision 40");

    String quoted = decisions.of(task);

    assertThat(quoted).startsWith("- decision 1\n").contains("- decision 39\n- decision 40");
  }
}
