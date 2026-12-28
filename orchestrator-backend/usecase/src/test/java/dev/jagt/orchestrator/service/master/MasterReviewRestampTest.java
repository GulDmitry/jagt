package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterReviewRestampTest {

  @TempDir private Path worktree;

  @Test
  @Tag("scenario:master/a-verdict-that-could-not-be-stamped-again")
  void answersTheFailureWhereTheVerdictCouldNotBeStoredAgain() {
    StateService state = stateService().withRoot(worktree).build();
    ReviewSeal seal = spy(new ReviewSeal(state));
    MasterReview reviews = new MasterReview(seal);
    TaskState task =
        aliasedTask("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
            .build()
            .withWork(
                w -> w.withTurn(new Turn("round-not-ready", 5, "", 5_000, Map.of(), List.of())));
    state.putTask("a1", task);
    reviews.write("a1", task, new StoredReview(3, "abc123", "", "", List.of()), "");
    doReturn(new Writing.Unwritten("disk full")).when(seal).store(any(), any(), any());

    Optional<Writing> restamped = reviews.restamp("a1", state.task("a1").orElseThrow());

    assertThat(restamped).contains(new Writing.Unwritten("disk full"));
  }
}
