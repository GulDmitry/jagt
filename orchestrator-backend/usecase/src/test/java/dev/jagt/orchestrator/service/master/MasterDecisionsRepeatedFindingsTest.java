package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MasterDecisionsRepeatedFindingsTest {

  @Test
  void knowsRepeatAcrossRestart(@TempDir Path worktree) {
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    var delay =
        new RoleFinding(
            "acceptance",
            new Finding("Foo.java", "the delay is never pinned", "", "blocking", "delay", "test"));
    new MasterDecisions(mock(WorktreeChanges.class)).returned(task, 1L, List.of(delay));

    var repeated =
        new MasterDecisions(mock(WorktreeChanges.class)).repeated(task, 2L, List.of(delay));

    assertThat(repeated).containsExactly(delay.identity());
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          Foo.java  | delay  | test      | the delay is never pinned | true
          Foo.java  | delay  | test      | no test applies the delay | true
          Foo.java  | Delay  | test      | the delay is never pinned | true
          Foo.java  | delay  | behaviour | the delay is never pinned | false
          Bar.java  | delay  | test      | the delay is never pinned | false
          Foo.java  | lock   | test      | the delay is never pinned | false
          """)
  void repeatsFindingOnlyUnderTheSameFileAnchorAndKindWhateverItsWords(
      String file,
      String anchor,
      String kind,
      String issue,
      boolean repeats,
      @TempDir Path worktree) {
    MasterDecisions decisions = new MasterDecisions(mock(WorktreeChanges.class));
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    decisions.returned(
        task,
        1L,
        List.of(
            new RoleFinding(
                "acceptance",
                new Finding(
                    "Foo.java", "every test injects zero", "", "blocking", "delay", "test"))));
    var now = new RoleFinding("developer", new Finding(file, issue, "", "blocking", anchor, kind));

    var repeated = decisions.repeated(task, 2L, List.of(now));

    assertThat(repeated.contains(now.identity())).isEqualTo(repeats);
  }

  @Test
  void settlesOnlyTheRoundItRecorded(@TempDir Path worktree) {
    MasterDecisions decisions = new MasterDecisions(mock(WorktreeChanges.class));
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.PLAN_PENDING).build();
    decisions.returned(task, 1L, List.of());

    assertThat(decisions.settled(task, 1L)).isTrue();
    assertThat(decisions.settled(task, 2L)).isFalse();
  }

  @Test
  void neverCountsAnEarlierRequestForEvidenceAsSettled(@TempDir Path worktree) {
    MasterDecisions decisions = new MasterDecisions(mock(WorktreeChanges.class));
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    var show =
        new RoleFinding(
            "acceptance",
            new Finding("Foo.java", "which caller reads v2", "", "unproven", "", "behaviour"));
    decisions.returned(task, 1L, List.of(show));

    var repeated = decisions.repeated(task, 2L, List.of(show));

    assertThat(repeated).isEmpty();
  }

  @Test
  void countsRoundActedOnAgainOnceSoItIsNoRepeatOfItself(@TempDir Path worktree) {
    MasterDecisions decisions = new MasterDecisions(mock(WorktreeChanges.class));
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    var delay =
        new RoleFinding(
            "acceptance",
            new Finding("Foo.java", "the delay is never pinned", "", "blocking", "delay", "test"));
    decisions.returned(task, 1L, List.of(delay));

    decisions.returned(task, 1L, List.of(delay));
    var again = decisions.repeated(task, 1L, List.of(delay));

    assertThat(again).isEmpty();
  }
}
