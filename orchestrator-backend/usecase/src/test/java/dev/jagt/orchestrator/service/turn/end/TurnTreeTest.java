package dev.jagt.orchestrator.service.turn.end;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestRepoChangeBuilder.repoChange;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.turn.TaskTurns;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TurnTreeTest {

  private final WorktreeChanges changes = mock(WorktreeChanges.class);
  private final TaskTurns turns = mock(TaskTurns.class);
  private final TurnMarks marks = mock(TurnMarks.class);
  private final TaskState task = aliasedTask("proj", "/wt", TaskStatus.DEPLOYED).build();

  @Test
  void secondEndOnTheSameTreePasses() {
    when(changes.state(task)).thenReturn(Optional.of("h:1"));
    when(turns.of("ABC-1")).thenReturn(Turn.none().withMark("turn-end:tree", "h:1"));

    assertThat(new TurnTree(changes, turns, marks).changedSinceLastEnd("ABC-1", task)).isFalse();
  }

  @Test
  void treeEditedSinceTheLastEndIsChanged() {
    when(changes.state(task)).thenReturn(Optional.of("h:2"));
    when(turns.of("ABC-1")).thenReturn(Turn.none().withMark("turn-end:tree", "h:1"));

    assertThat(new TurnTree(changes, turns, marks).changedSinceLastEnd("ABC-1", task)).isTrue();
    verify(marks).mark("ABC-1", "turn-end:tree", "h:2");
  }

  @Test
  void theFirstEndWithUncommittedWorkIsChanged() {
    when(changes.state(task)).thenReturn(Optional.of("h:1"));
    when(turns.of("ABC-1")).thenReturn(Turn.none());
    when(changes.snapshot(task))
        .thenReturn(Map.of("proj", repoChange("proj").withTrackedChanged(true).build()));

    assertThat(new TurnTree(changes, turns, marks).changedSinceLastEnd("ABC-1", task)).isTrue();
    verify(marks).mark("ABC-1", "turn-end:tree", "h:1");
  }

  @Test
  void theFirstEndOnCleanTreeIsNotChanged() {
    when(changes.state(task)).thenReturn(Optional.of("h:1"));
    when(turns.of("ABC-1")).thenReturn(Turn.none());
    when(changes.snapshot(task)).thenReturn(Map.of("proj", repoChange("proj").build()));

    assertThat(new TurnTree(changes, turns, marks).changedSinceLastEnd("ABC-1", task)).isFalse();
  }

  @Test
  void treeGitCannotReadIsNotChangedAndNotMarked() {
    when(changes.state(task)).thenReturn(Optional.empty());

    assertThat(new TurnTree(changes, turns, marks).changedSinceLastEnd("ABC-1", task)).isFalse();
    verify(marks, never()).mark(anyString(), anyString(), anyString());
  }
}
