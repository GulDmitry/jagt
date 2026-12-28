package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReviewedRoundsTest {

  private final ReviewedRounds rounds = new ReviewedRounds();

  @Test
  void namesTheCommitsOfTheNewestEarlierRoundReadAndNoneForTheFirstRound(@TempDir Path worktree) {
    TaskState first =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
            .build()
            .withWork(
                w -> w.withTurn(new Turn("round-not-ready", 1, "", 1_000, Map.of(), List.of())));
    TaskState second =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
            .build()
            .withWork(
                w -> w.withTurn(new Turn("round-not-ready", 2, "", 1_000, Map.of(), List.of())));
    rounds.reviewed(first, Map.of("proj", "aaa1111"));
    rounds.reviewed(second, Map.of("proj", "bbb2222"));

    assertThat(rounds.judgedHeads(first)).isEmpty();
    assertThat(rounds.judgedHeads(second)).containsExactlyEntriesOf(Map.of("proj", "aaa1111"));
    TaskState third =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
            .build()
            .withWork(
                w -> w.withTurn(new Turn("round-not-ready", 3, "", 1_000, Map.of(), List.of())));

    assertThat(rounds.judgedHeads(third)).containsExactlyEntriesOf(Map.of("proj", "bbb2222"));
  }

  @Test
  void keepsOneCommitSetWhenTheSameRoundIsReadTwice(@TempDir Path worktree) {
    TaskState first =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
            .build()
            .withWork(
                w -> w.withTurn(new Turn("round-not-ready", 1, "", 1_000, Map.of(), List.of())));
    TaskState second =
        first.withWork(
            w -> w.withTurn(new Turn("round-not-ready", 2, "", 1_000, Map.of(), List.of())));
    rounds.reviewed(first, Map.of("proj", "aaa1111"));
    rounds.reviewed(first, Map.of("proj", "ccc3333"));

    assertThat(rounds.judgedHeads(second)).containsExactlyEntriesOf(Map.of("proj", "ccc3333"));
  }

  @Test
  void namesNoCommitsWhereTheRoundsFileWasWrittenBeforeCommitsWereKept(@TempDir Path worktree)
      throws Exception {
    Files.writeString(
        worktree.resolve(MasterDecisions.STORED), "{\"rounds\":[],\"answers\":[],\"notDue\":\"\"}");
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
            .build()
            .withWork(
                w -> w.withTurn(new Turn("round-not-ready", 2, "", 1_000, Map.of(), List.of())));

    assertThat(rounds.judgedHeads(task)).isEmpty();
  }
}
