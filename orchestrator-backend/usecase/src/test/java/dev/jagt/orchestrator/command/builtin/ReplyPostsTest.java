package dev.jagt.orchestrator.command.builtin;

import static dev.jagt.orchestrator.service.review.TestRoundOpenedTaskBuilder.roundOpenedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReviewDrafts;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.review.AiLine;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReplyPostsTest {

  private static final String FILE =
      """
      ## http://mr/1#note_21
      Author: person alice
      > rename
      FIXED - Done.

      ## http://mr/1#note_22
      Author: bot review-bot
      > typo
      NO CHANGE - Kept on purpose.

      ## http://mr/1#note_23
      Author: person bob
      > leak
      FIXED - Closed.
      """;

  private final RequestNotes notes = mock(RequestNotes.class);
  private final ConfigService config = mock(ConfigService.class);
  private final CodeHost host = mock(CodeHost.class);
  private final ReviewDrafts reviewDrafts = new ReviewDrafts(config, host);
  private final ReplyPosts poster =
      new ReplyPosts(reviewDrafts, notes, config, mock(StateService.class));

  @BeforeEach
  void hostHoldsThreads() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(host.resolvedNotes(any(), any())).thenReturn(new Reading.Gone<>());
    when(notes.notes("api", "http://mr/1"))
        .thenReturn(
            Billed.read(
                List.of(
                    RequestNote.defaults().withId("21"),
                    RequestNote.defaults().withId("22"),
                    RequestNote.defaults().withId("23")),
                TokenUsage.NONE));
    when(notes.post(eq("api"), eq("http://mr/1"), any()))
        .thenReturn(new Answer<>(Optional.of("99"), TokenUsage.NONE, ""));
  }

  @Test
  @Tag("scenario:review-actors/p8-the-human-posts-picked-blocks")
  void postsTheTwoPickedBlocksIntoTheirOwnThreadsAndLeavesTheThirdPending(@TempDir Path worktree)
      throws Exception {
    Files.writeString(worktree.resolve("review_replies.md"), FILE);
    Map<String, String> picked = Map.of("21", "Done.", "23", "fixed");

    ReplyPosts.Posts result = poster.post(roundOpenedTask(worktree).buildOnRequest(), picked);

    assertThat(result.posted()).containsExactlyInAnyOrder("21", "23");
    assertThat(result.failed()).isEmpty();
    verify(notes)
        .post(
            eq("api"),
            eq("http://mr/1"),
            argThat(draft ->
                "21".equals(draft.replyTo()) && (AiLine.TEXT + "\n\nDone.").equals(draft.body())));
    verify(notes)
        .post(
            eq("api"),
            eq("http://mr/1"),
            argThat(draft -> "23".equals(draft.replyTo()) && "fixed".equals(draft.body())));
    assertThat(Files.readString(worktree.resolve("review_replies.md"))).isEqualTo(FILE);
    assertThat(reviewDrafts.drafted(roundOpenedTask(worktree).buildOnRequest())).isTrue();
  }

  @Test
  @Tag("scenario:review-actors/p8-the-human-posts-picked-blocks")
  void spendsTheFileOnceEveryBlockIsPosted(@TempDir Path worktree) throws Exception {
    Files.writeString(worktree.resolve("review_replies.md"), FILE);
    Map<String, String> all = Map.of("21", "Done.", "22", "Kept on purpose.", "23", "Closed.");

    poster.post(roundOpenedTask(worktree).buildOnRequest(), all);

    assertThat(reviewDrafts.drafted(roundOpenedTask(worktree).buildOnRequest())).isFalse();
  }

  @Test
  @Tag("scenario:review-actors/p9-the-host-refuses-a-pick")
  void namesTheRefusedBlockKeepsItPendingAndPostsTheOthers(@TempDir Path worktree)
      throws Exception {
    when(notes.post(eq("api"), eq("http://mr/1"), argThat(draft -> "22".equals(draft.replyTo()))))
        .thenReturn(Answer.<String>failed(TokenUsage.NONE, "403 forbidden"));
    Files.writeString(worktree.resolve("review_replies.md"), FILE);
    Map<String, String> picked = Map.of("21", "Done.", "22", "my edit");

    ReplyPosts.Posts result = poster.post(roundOpenedTask(worktree).buildOnRequest(), picked);

    assertThat(result.posted()).containsExactly("21");
    assertThat(result.failed()).containsExactly(Map.entry("22", "403 forbidden"));
    assertThat(Files.readString(worktree.resolve("review_replies.md"))).isEqualTo(FILE);
    assertThat(reviewDrafts.drafted(roundOpenedTask(worktree).buildOnRequest())).isTrue();
  }

  @Test
  @Tag("scenario:review-actors/a-second-press-while-a-post-is-in-flight")
  void postsBlockOnceWhenAnotherPressArrivesBeforeTheFirstIsRemembered(@TempDir Path worktree)
      throws Exception {
    Files.writeString(worktree.resolve("review_replies.md"), FILE);
    var task = roundOpenedTask(worktree).buildOnRequest();
    ReplyPosts.Posts[] second = new ReplyPosts.Posts[1];
    when(notes.post(eq("api"), eq("http://mr/1"), any()))
        .thenAnswer(_ -> {
          if (second[0] == null) {
            second[0] = poster.post(task, Map.of("21", "Done."));
          }
          return new Answer<>(Optional.of("99"), TokenUsage.NONE, "");
        });

    ReplyPosts.Posts first = poster.post(task, Map.of("21", "Done."));

    assertThat(first.posted()).containsExactly("21");
    assertThat(second[0].posted()).isEmpty();
    assertThat(second[0].failed()).containsOnlyKeys("21");
    verify(notes).post(eq("api"), eq("http://mr/1"), any());
  }

  @Test
  @Tag("scenario:review-actors/a-second-press-while-a-post-is-in-flight")
  void refusesBlockPostedBeforeWithoutPostingItAgain(@TempDir Path worktree) throws Exception {
    Files.writeString(worktree.resolve("review_replies.md"), FILE);
    var task = roundOpenedTask(worktree).buildOnRequest();
    poster.post(task, Map.of("21", "Done."));

    ReplyPosts.Posts again = poster.post(task, Map.of("21", "Done."));

    assertThat(again.posted()).isEmpty();
    verify(notes).post(eq("api"), eq("http://mr/1"), any());
  }

  @Test
  void answersNoPickNamingNoNoteForTheBlockWithoutNoteNumber(@TempDir Path worktree)
      throws Exception {
    Files.writeString(
        worktree.resolve("review_replies.md"),
        """
        ## http://mr/1
        Author: person alice
        > rename
        FIXED - Done.
        """);

    ReplyPosts.Posts result =
        poster.post(roundOpenedTask(worktree).buildOnRequest(), Map.of("", "Done."));

    assertThat(result.failed())
        .containsExactly(Map.entry("", "no pending block answers that note"));
  }

  @Test
  void refusesReviewerBlocksAndEmptyRepliesWithoutPosting(@TempDir Path worktree) throws Exception {
    Files.writeString(
        worktree.resolve("review_replies.md"),
        """
        ## http://mr/1#note_21
        Author: reviewer
        > x
        FIXED - Done.

        ## http://mr/1#note_22
        Author: person alice
        > y
        FIXED - Done.
        """);
    Map<String, String> picked = Map.of("21", "Done.", "22", "  ");

    ReplyPosts.Posts result = poster.post(roundOpenedTask(worktree).buildOnRequest(), picked);

    assertThat(result.posted()).isEmpty();
    assertThat(result.failed()).containsOnlyKeys("21", "22");
  }

  @Test
  void refusesBlockOfUnknownAuthorNamingItsKind(@TempDir Path worktree) throws Exception {
    Files.writeString(
        worktree.resolve("review_replies.md"),
        """
        ## http://mr/1#note_21
        Author: unknown
        > x
        FIXED - Done.
        """);

    ReplyPosts.Posts result =
        poster.post(roundOpenedTask(worktree).buildOnRequest(), Map.of("21", "Done."));

    assertThat(result.failed()).containsExactly(Map.entry("21", "a unknown block is never posted"));
  }
}
