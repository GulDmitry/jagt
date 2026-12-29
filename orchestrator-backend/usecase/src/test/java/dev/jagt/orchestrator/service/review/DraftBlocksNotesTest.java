package dev.jagt.orchestrator.service.review;

import static dev.jagt.orchestrator.service.review.TestRoundOpenedTaskBuilder.roundOpenedTask;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.review.AiLine;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DraftBlocksNotesTest {

  private static final String FILE =
      """
      ## http://mr/1#note_21
      Author: person alice
      FIXED - Done.

      ## http://mr/1#note_22
      Author: person bob
      FIXED - Closed.
      """;

  @Test
  @Tag("scenario:review-actors/a-ship-after-the-board-posted")
  void namesOnlyTheNotesWhoseBlockWasPostedFromTheBoard(@TempDir Path worktree) throws Exception {
    Files.writeString(worktree.resolve("review_replies.md"), FILE);
    Files.createDirectories(worktree.resolve(".jagt"));
    Files.writeString(
        worktree.resolve(".jagt/posted_replies"), "21@" + Turn.digestOf("Done.") + "\n");

    assertThat(DraftBlocks.postedNotes(roundOpenedTask(worktree).buildOnRequest()))
        .containsExactly("21");
  }

  @Test
  @Tag("scenario:review-actors/a-ship-after-the-board-posted")
  void namesNoNoteWhoseReplyChangedSinceItWasPosted(@TempDir Path worktree) throws Exception {
    Files.writeString(worktree.resolve("review_replies.md"), FILE);
    Files.createDirectories(worktree.resolve(".jagt"));
    Files.writeString(
        worktree.resolve(".jagt/posted_replies"), "21@" + Turn.digestOf(AiLine.TEXT) + "\n");

    assertThat(DraftBlocks.postedNotes(roundOpenedTask(worktree).buildOnRequest())).isEmpty();
  }
}
