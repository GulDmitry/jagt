package dev.jagt.orchestrator.command.builtin;

import static dev.jagt.orchestrator.service.review.TestRoundOpenedTaskBuilder.roundOpenedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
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
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReplyPostsLogTest {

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
      """;

  private final RequestNotes notes = mock(RequestNotes.class);
  private final ConfigService config = mock(ConfigService.class);
  private final CodeHost host = mock(CodeHost.class);
  private final StateService state = mock(StateService.class);
  private final ReplyPosts poster =
      new ReplyPosts(new ReviewDrafts(config, host), notes, config, state);

  @Test
  @Tag("scenario:review-actors/a1-two-posts-of-one-text")
  void pressLogsEachPickedNoteItsRefusalAndOneSummaryOnTheBoardPath(@TempDir Path worktree)
      throws Exception {
    Files.writeString(worktree.resolve("review_replies.md"), FILE);
    when(state.canonicalTaskId("ABC-42")).thenReturn("ABC-42");
    when(state.task("ABC-42")).thenReturn(Optional.of(roundOpenedTask(worktree).buildOnRequest()));
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(notes.post(eq("api"), eq("http://mr/1"), argThat(draft -> "21".equals(draft.replyTo()))))
        .thenReturn(new Answer<>(Optional.of("99"), TokenUsage.NONE, ""));
    when(notes.post(eq("api"), eq("http://mr/1"), argThat(draft -> "22".equals(draft.replyTo()))))
        .thenReturn(Answer.<String>failed(TokenUsage.NONE, "403 forbidden"));
    List<RequestNote> threads =
        List.of(RequestNote.defaults().withId("21"), RequestNote.defaults().withId("22"));
    when(notes.notes("api", "http://mr/1")).thenReturn(Billed.read(threads, TokenUsage.NONE));
    when(host.resolvedNotes(any(), any())).thenReturn(new Reading.Gone<>());

    try (FakeLogCapture log = new FakeLogCapture(ReplyPostsAudit.class)) {
      poster.press("ABC-42", "{\"21\":\"Done.\",\"22\":\"my edit\"}");

      assertThat(log.events())
          .extracting(event -> event.getLevel() + " " + event.getMessage())
          .containsExactly(
              "INFO picked reply posted",
              "WARN picked reply post failed",
              "INFO picked replies done");
      assertThat(log.events())
          .flatExtracting(ILoggingEvent::getKeyValuePairs)
          .extracting(pair -> pair.key + "=" + pair.value)
          .contains(
              "task=ABC-42",
              "note=21",
              "note=22",
              "path=board",
              "cause=403 forbidden",
              "posted=1",
              "failed=1")
          .noneMatch(pair -> pair.contains("my edit"));
    }
  }
}
