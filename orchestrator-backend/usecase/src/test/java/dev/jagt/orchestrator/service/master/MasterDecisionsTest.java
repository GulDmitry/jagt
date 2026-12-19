package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MasterDecisionsTest {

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
        new MasterDecisions(mock(WorktreeChanges.class)).returned(task, 2L, List.of(delay));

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

    var returned = decisions.returned(task, 2L, List.of(now));

    assertThat(returned.contains(now.identity())).isEqualTo(repeats);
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

    var returned = decisions.returned(task, 2L, List.of(show));

    assertThat(returned).isEmpty();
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

    var again = decisions.returned(task, 1L, List.of(delay));

    assertThat(again).isEmpty();
  }

  @Test
  void readsBackWhatWasRecordedAsDecidedWithoutItsTrailingBlankSpace(@TempDir Path worktree) {
    MasterDecisions decisions = new MasterDecisions(mock(WorktreeChanges.class));
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();

    decisions.record(task, "- keep v2 beside v3  ");

    assertThat(decisions.of(task)).isEqualTo("- keep v2 beside v3");
  }

  @Test
  void dropsDecisionAsGoneAtInfoWhereDoneRemovedTheWorktree(@TempDir Path root) {
    Path removed = root.resolve("removed");
    MasterDecisions decisions = new MasterDecisions(mock(WorktreeChanges.class));
    TaskState task =
        TaskStateBuilder.of("proj", removed.toString(), TaskStatus.REVIEW_PENDING).build();
    try (FakeLogCapture log = new FakeLogCapture("dev.jagt.orchestrator.service.master")) {
      decisions.record(task, "- keep v2 beside v3");

      assertThat(log.events()).extracting(ILoggingEvent::getLevel).containsExactly(Level.INFO);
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
