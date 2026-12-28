package dev.jagt.orchestrator.service.review;

import static dev.jagt.orchestrator.service.review.TestRoundOpenedTaskBuilder.roundOpenedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.RoundState.DraftedBlock;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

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

  @Test
  void aNoteTheHostReadResolvedIsNotAwaitedAndTheOtherIs(@TempDir Path worktree)
      throws IOException {
    Files.writeString(worktree.resolve("review_replies.md"), REPLIES);
    TaskState task =
        TaskStateBuilder.of("api", worktree.toString(), TaskStatus.REVIEW_PENDING)
            .repos(List.of(TaskRepo.of("api", worktree.toString()).withMrUrl("http://mr/1")))
            .build();
    CodeHost host = mock(CodeHost.class);
    when(host.resolvedNotes("api", "http://mr/1")).thenReturn(new Reading.Read<>(List.of("1")));

    assertThat(DraftBlocks.awaiting(task, DraftBlocks.read(task), host))
        .extracting(ReplyBlocks.Block::note)
        .contains("2")
        .doesNotContain("1");
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("reposWithoutOpenRequest")
  void asksTheHostNothingForRepoWithoutOpenRequest(
      String repoIs, String project, String requestUrl, @TempDir Path worktree) throws IOException {
    Files.writeString(worktree.resolve("review_replies.md"), REPLIES);
    TaskState task =
        TaskStateBuilder.of("api", worktree.toString(), TaskStatus.REVIEW_PENDING)
            .repos(List.of(TaskRepo.of(project, worktree.toString()).withMrUrl(requestUrl)))
            .build();
    CodeHost host = mock(CodeHost.class);

    List<ReplyBlocks.Block> awaiting = DraftBlocks.awaiting(task, DraftBlocks.read(task), host);

    assertThat(awaiting).as(repoIs).extracting(ReplyBlocks.Block::note).contains("1", "2");
    verify(host, never()).resolvedNotes(any(), any());
  }

  static Stream<Arguments> reposWithoutOpenRequest() {
    return Stream.of(
        Arguments.of("no request yet", "api", null),
        Arguments.of("a blank request address", "api", " "),
        Arguments.of("no project", null, "http://mr/1"));
  }
}
