package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterDecisionsAnswerCountTest {

  @Test
  void countsTheAnswersGivenOverTreeNothingChangedIn(@TempDir Path worktree) {
    WorktreeChanges changes = mock(WorktreeChanges.class);
    MasterDecisions decisions = new MasterDecisions(changes);
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    when(changes.state(task)).thenReturn(Optional.of("abc:1;"));

    decisions.answered(task);
    decisions.answered(task);
    decisions.answered(task);

    assertThat(decisions.answersOverThisTree(task)).isEqualTo(3);
  }

  @Test
  void countsOnlyTheSameQuestionOverAnUnchangedTree(@TempDir Path worktree) {
    WorktreeChanges changes = mock(WorktreeChanges.class);
    MasterDecisions decisions = new MasterDecisions(changes);
    TaskState first =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
            .standing(sb -> sb.message("keep v2?"))
            .build();
    TaskState second =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
            .standing(sb -> sb.message("rename it?"))
            .build();
    when(changes.state(first)).thenReturn(Optional.of("abc:1;"));
    when(changes.state(second)).thenReturn(Optional.of("abc:1;"));
    decisions.answered(first);
    decisions.answered(second);
    decisions.answered(first);

    int given = decisions.answersOverThisTree(second);

    assertThat(given).isEqualTo(1);
  }

  @Test
  void countsNoneOnceTheTreeChanged(@TempDir Path worktree) {
    WorktreeChanges changes = mock(WorktreeChanges.class);
    MasterDecisions decisions = new MasterDecisions(changes);
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    when(changes.state(task))
        .thenReturn(Optional.of("abc:1;"))
        .thenReturn(Optional.of("abc:1;"))
        .thenReturn(Optional.of("abc:2;"));

    decisions.answered(task);
    decisions.answered(task);

    assertThat(decisions.answersOverThisTree(task)).isZero();
  }

  @Test
  void keepsTheAnswersOverTreeAcrossRestart(@TempDir Path worktree) {
    WorktreeChanges changes = mock(WorktreeChanges.class);
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    when(changes.state(task)).thenReturn(Optional.of("abc:1;"));
    new MasterDecisions(changes).answered(task);
    new MasterDecisions(changes).answered(task);

    int given = new MasterDecisions(changes).answersOverThisTree(task);

    assertThat(given).isEqualTo(2);
  }
}
