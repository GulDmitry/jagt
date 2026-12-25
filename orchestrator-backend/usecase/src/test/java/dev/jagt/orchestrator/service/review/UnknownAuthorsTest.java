package dev.jagt.orchestrator.service.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ThreadAuthors;
import dev.jagt.orchestrator.service.round.RoundSource;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UnknownAuthorsTest {

  private final ThreadAuthors threads = mock(ThreadAuthors.class);
  private final UnknownAuthors authors = new UnknownAuthors(threads);

  @Test
  void rewritesTheLineOfAnUnknownBlockToTheKindTheHostNowNamesAndNoOther(@TempDir Path worktree)
      throws IOException {
    Path replies = worktree.resolve("review_replies.md");
    Files.writeString(
        replies,
        """
        ## http://mr/1#note_1
        Author: person alice

        A.

        ## http://mr/2#note_2
        Author: unknown review-bot

        B.
        """);
    TaskState task =
        TaskStateBuilder.of("demo", worktree.toString(), TaskStatus.REVIEW_PENDING)
            .repos(
                List.of(
                    new TaskRepo("demo", worktree.toString(), null, "http://mr/2"),
                    new TaskRepo("web", "/wt-web", null, "http://mr/1")))
            .build();
    when(threads.lines(
            "ABC-42",
            RoundSource.REQUEST,
            "http://mr/1,http://mr/2",
            List.of("http://mr/2#note_2\nreview-bot:")))
        .thenReturn(List.of("Author: bot review-bot"));

    authors.relabel("ABC-42", task);

    assertThat(replies)
        .content()
        .isEqualTo(
            """
            ## http://mr/1#note_1
            Author: person alice

            A.

            ## http://mr/2#note_2
            Author: bot review-bot

            B.
            """);
  }

  @Test
  void leavesTheFileAsItIsWhereTheHostStillCannotNameTheKind(@TempDir Path worktree)
      throws IOException {
    Path replies = worktree.resolve("review_replies.md");
    String drafted = "## http://mr/1#note_1\nAuthor: unknown review-bot\n\nB.\n";
    Files.writeString(replies, drafted);
    TaskState task =
        TaskStateBuilder.of("demo", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    when(threads.lines(any(), any(), any(), any()))
        .thenReturn(List.of("Author: unknown review-bot"));

    authors.relabel("ABC-42", task);

    assertThat(replies).content().isEqualTo(drafted);
  }

  @Test
  void asksTheHostNothingWhereNoBlockIsUnknown(@TempDir Path worktree) throws IOException {
    Files.writeString(
        worktree.resolve("review_replies.md"),
        "## http://mr/1#note_1\nAuthor: person alice\n\nA.\n");
    TaskState task =
        TaskStateBuilder.of("demo", worktree.toString(), TaskStatus.REVIEW_PENDING).build();

    authors.relabel("ABC-42", task);

    verify(threads, never()).lines(any(), eq(RoundSource.REQUEST), any(), any());
  }

  @Test
  void createsNoFileWhereTheTaskHasNone(@TempDir Path worktree) {
    TaskState task =
        TaskStateBuilder.of("demo", worktree.toString(), TaskStatus.REVIEW_PENDING).build();

    authors.relabel("ABC-42", task);

    assertThat(worktree.resolve("review_replies.md")).doesNotExist();
  }
}
