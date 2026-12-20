package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterDecisionsStandingCauseTest {

  @Test
  void reportsOneCauseOnceAcrossRestartWhileItStands(@TempDir Path worktree) {
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();

    boolean first = new MasterDecisions(mock(WorktreeChanges.class)).notDue(task, "drafts held");
    boolean again = new MasterDecisions(mock(WorktreeChanges.class)).notDue(task, "drafts held");

    assertThat(first).isTrue();
    assertThat(again).isFalse();
  }

  @Test
  void reportsTheSameCauseAgainOnceTheTaskShipped(@TempDir Path worktree) {
    MasterDecisions decisions = new MasterDecisions(mock(WorktreeChanges.class));
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    decisions.notDue(task, "drafts held");

    decisions.shipped(task);

    assertThat(decisions.notDue(task, "drafts held")).isTrue();
  }

  @Test
  void keepsTheStandingCauseWhenOneRoundIsRecorded(@TempDir Path worktree) {
    MasterDecisions decisions = new MasterDecisions(mock(WorktreeChanges.class));
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    decisions.notDue(task, "drafts held");

    decisions.returned(task, 1L, List.of());

    assertThat(decisions.notDue(task, "drafts held")).isFalse();
  }
}
