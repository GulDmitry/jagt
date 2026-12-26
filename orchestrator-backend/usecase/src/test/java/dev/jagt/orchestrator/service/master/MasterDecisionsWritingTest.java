package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Writing;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterDecisionsWritingTest {

  private final WorktreeChanges changes = mock(WorktreeChanges.class);
  private final MasterDecisions decisions = new MasterDecisions(changes);

  @Test
  @Tag("scenario:unattended-work/a-task-moved-on-while-a-job-read-it")
  void answersGoneForTheRoundWhereDoneRemovedTheWorktree(@TempDir Path root) {
    Path removed = root.resolve("removed");
    TaskState task =
        TaskStateBuilder.of("proj", removed.toString(), TaskStatus.REVIEW_PENDING).build();

    Writing recorded = decisions.returned(task, 1L, List.of());

    assertThat(recorded).isEqualTo(new Writing.Gone(removed.toString()));
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void answersUnwrittenForTheRoundWhereTheRecordsFolderIsTakenByFile(@TempDir Path worktree)
      throws IOException {
    Files.writeString(worktree.resolve(".jagt"), "not a folder");
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();

    Writing recorded = decisions.returned(task, 1L, List.of());

    assertThat(recorded).isInstanceOf(Writing.Unwritten.class);
  }

  @Test
  @Tag("scenario:unattended-work/a-task-moved-on-while-a-job-read-it")
  void answersGoneForTheAnswerWhereDoneRemovedTheWorktree(@TempDir Path root) {
    Path removed = root.resolve("removed");
    TaskState task =
        TaskStateBuilder.of("proj", removed.toString(), TaskStatus.REVIEW_PENDING).build();
    when(changes.state(task)).thenReturn(Optional.of("tree"));

    Writing recorded = decisions.answered(task);

    assertThat(recorded).isEqualTo(new Writing.Gone(removed.toString()));
  }

  @Test
  void answersWrittenForTheAnswerWhereNoTreeIsKnownAndNothingIsKept(@TempDir Path root) {
    TaskState task =
        TaskStateBuilder.of("proj", root.resolve("removed").toString(), TaskStatus.REVIEW_PENDING)
            .build();
    when(changes.state(task)).thenReturn(Optional.empty());

    Writing recorded = decisions.answered(task);

    assertThat(recorded).isEqualTo(new Writing.Written());
  }

  @Test
  @Tag("scenario:unattended-work/a-task-moved-on-while-a-job-read-it")
  void answersGoneForTheStandingCauseWhereDoneRemovedTheWorktree(@TempDir Path root) {
    Path removed = root.resolve("removed");
    TaskState task =
        TaskStateBuilder.of("proj", removed.toString(), TaskStatus.REVIEW_PENDING).build();

    Optional<Writing> noted = decisions.notDue(task, "drafts held");

    assertThat(noted).contains(new Writing.Gone(removed.toString()));
  }

  @Test
  void answersWrittenForTheShipWhereNoCauseWasKept(@TempDir Path worktree) {
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();

    Writing shipped = decisions.shipped(task);

    assertThat(shipped).isEqualTo(new Writing.Written());
  }

  @Test
  void clearsTheStandingCauseAndAnswersWrittenWhereTheShipWasMade(@TempDir Path worktree) {
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    decisions.notDue(task, "drafts held");

    Writing shipped = decisions.shipped(task);

    assertThat(shipped).isEqualTo(new Writing.Written());
    assertThat(decisions.notDue(task, "drafts held")).isPresent();
  }
}
