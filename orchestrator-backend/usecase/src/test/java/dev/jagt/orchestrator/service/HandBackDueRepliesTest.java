package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestRelayedRoundTaskBuilder.relayedRoundTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.session.OfferedModels;
import dev.jagt.orchestrator.service.worktree.TaskSpecs;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HandBackDueRepliesTest {

  private static final String TWO_THREADS = "thread t1 21\nthread t2 22";

  private final HandBackDue due =
      new HandBackDue(mock(WorktreeDiffs.class), mock(TaskSpecs.class), mock(OfferedModels.class));

  @Test
  @Tag("scenario:review/a-round-relayed-again-over-answered-threads")
  void owesNothingWhenEveryRelayedThreadHoldsBlockWrittenBeforeTheRoundWasRelayedAgain(
      @TempDir Path worktree) throws Exception {
    Path replies = worktree.resolve("review_replies.md");
    Files.writeString(
        replies,
        """
        ## http://mr/1#note_21
        Author: person alice
        FIXED - Done.

        ## http://mr/1#note_22
        Author: person bob
        NO CHANGE - Kept.
        """);
    Files.setLastModifiedTime(replies, FileTime.fromMillis(0));

    assertThat(due.unanswered(relayedRoundTask(worktree).withKey(TWO_THREADS).build())).isEmpty();
  }

  @Test
  @Tag("scenario:review/a-round-relayed-again-over-answered-threads")
  void owesTheRoundWhileRelayedThreadHoldsNoBlock(@TempDir Path worktree) throws Exception {
    Files.writeString(
        worktree.resolve("review_replies.md"),
        """
        ## http://mr/1#note_21
        Author: person alice
        FIXED - Done.
        """);

    assertThat(due.unanswered(relayedRoundTask(worktree).withKey(TWO_THREADS).build()))
        .hasValueSatisfying(round -> assertThat(round.threads()).isEqualTo(2));
  }

  @Test
  @Tag("scenario:review/a-round-relayed-again-over-answered-threads")
  void owesNothingWhenThreadsAreAnsweredInTheFilesOfTwoRepositories(
      @TempDir Path first, @TempDir Path second) throws Exception {
    Files.writeString(
        first.resolve("review_replies.md"),
        """
        ## http://mr/1#note_21
        Author: person alice
        FIXED - Done.
        """);
    Files.writeString(
        second.resolve("review_replies.md"),
        """
        ## http://mr/2#note_22
        Author: person bob
        NO CHANGE - Kept.
        """);
    TaskState task =
        relayedRoundTask(first)
            .withKey(
                """
                thread sng:t1 sng:21
                thread sng-front:t2 sng-front:22\
                """)
            .build()
            .toBuilder()
            .repos(
                List.of(
                    TaskRepo.of("proj", first.toString()), TaskRepo.of("other", second.toString())))
            .build();

    assertThat(due.unanswered(task)).isEmpty();
  }

  @Test
  @Tag("scenario:review/a-round-relayed-again-over-answered-threads")
  void owesNothingWhenFileLineBlocksMatchPreShipThreadsInNumber(@TempDir Path worktree)
      throws Exception {
    Files.writeString(
        worktree.resolve("review_replies.md"),
        """
        ## deployment/application/base/deployment.yaml:103
        Author: reviewer
        > a quoted finding
        QUESTION - Is this port intended?

        ## src/login.js:7
        Author: reviewer
        FIXED - Done.
        """);

    assertThat(
            due.unanswered(
                relayedRoundTask(worktree)
                    .withKey(
                        """
                        thread 5c9ecfb7aa 5c9ecfb7aa
                        thread 9d8e7f6a11 9d8e7f6a11\
                        """)
                    .build()))
        .isEmpty();
  }

  @Test
  @Tag("scenario:review/a-round-relayed-again-over-answered-threads")
  void owesTheRoundWhilePreShipThreadsOutnumberTheBlocks(@TempDir Path worktree) throws Exception {
    Files.writeString(
        worktree.resolve("review_replies.md"),
        """
        ## deployment/application/base/deployment.yaml:103
        Author: reviewer
        QUESTION - Is this port intended?
        """);

    assertThat(
            due.unanswered(
                relayedRoundTask(worktree)
                    .withKey(
                        """
                        thread 5c9ecfb7aa 5c9ecfb7aa
                        thread 9d8e7f6a11 9d8e7f6a11\
                        """)
                    .build()))
        .isPresent();
  }

  @Test
  @Tag("scenario:review/a-round-relayed-again-over-answered-threads")
  void owesTheRoundWhereNoRepliesFileWasWritten(@TempDir Path worktree) {
    assertThat(due.unanswered(relayedRoundTask(worktree).withKey(TWO_THREADS).build())).isPresent();
  }
}
