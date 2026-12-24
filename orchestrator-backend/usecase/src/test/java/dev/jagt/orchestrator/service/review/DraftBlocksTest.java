package dev.jagt.orchestrator.service.review;

import static dev.jagt.orchestrator.service.review.TestRoundOpenedTaskBuilder.roundOpenedTask;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.view.RoundState.DraftedBlock;
import dev.jagt.orchestrator.task.TaskState;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DraftBlocksTest {

  private static final String REPLIES =
      """
      ## http://mr/1#note_1
      Author: person alice
      > rename
      FIXED - Done.

      ## http://mr/1#note_2
      Author: bot review-bot
      > typo
      Will look at it.

      ## http://mr/1#note_3
      Author: reviewer
      > leak
      FIXED - Gone.

      ## http://mr/1#note_4
      Author: unknown dana
      > x
      FIXED - Done.

      ## http://mr/1#note_5
      Author: person alice
      > empty
      FIXED
      """;

  @Test
  void aReviewersAndAnUnknownBlockHaveNoBoxAndAnEmptyReplyNone(@TempDir Path worktree)
      throws IOException {
    Files.writeString(worktree.resolve("review_replies.md"), REPLIES);

    assertThat(DraftBlocks.postable(roundOpenedTask(worktree).build()))
        .containsExactly(
            new DraftedBlock("1", "alice", "Done."),
            new DraftedBlock("2", "review-bot", "Will look at it."));
  }

  @Test
  void aBlockPostedFromTheBoardHasNoBoxAndTheFileStaysAsTheSessionWroteIt(@TempDir Path worktree)
      throws IOException {
    Path file = worktree.resolve("review_replies.md");
    Files.writeString(file, REPLIES);
    TaskState task = roundOpenedTask(worktree).build();
    ReplyBlocks.Block first = DraftBlocks.read(task).getFirst();

    DraftFiles.markPosted(task, first);

    assertThat(DraftBlocks.postable(task)).extracting(DraftedBlock::note).containsExactly("2");
    assertThat(file).hasContent(REPLIES);
  }
}
