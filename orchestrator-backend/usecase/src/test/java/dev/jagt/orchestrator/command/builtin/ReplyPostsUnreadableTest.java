package dev.jagt.orchestrator.command.builtin;

import static dev.jagt.orchestrator.service.review.TestRoundOpenedTaskBuilder.roundOpenedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReviewDrafts;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReplyPostsUnreadableTest {

  @Test
  void namesTheHostsOwnFailureWhereTheRequestsNotesCannotBeRead(@TempDir Path worktree)
      throws Exception {
    RequestNotes notes = mock(RequestNotes.class);
    ConfigService config = mock(ConfigService.class);
    CodeHost host = mock(CodeHost.class);
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(host.resolvedNotes(any(), any())).thenReturn(new Reading.Gone<>());
    when(notes.notes("api", "http://mr/1"))
        .thenReturn(
            new Billed<>(
                new Reading.Unreadable<>(Observation.Cause.FAILED),
                TokenUsage.NONE,
                "host unreachable",
                0));
    ReplyPosts poster =
        new ReplyPosts(new ReviewDrafts(config, host), notes, config, mock(StateService.class));
    Files.writeString(
        worktree.resolve("review_replies.md"),
        """
        ## http://mr/1#note_21
        Author: person alice
        > rename
        FIXED - Done.
        """);

    ReplyPosts.Posts result =
        poster.post(roundOpenedTask(worktree).buildOnRequest(), Map.of("21", "Done."));

    assertThat(result.failed()).containsExactly(Map.entry("21", "host unreachable"));
  }
}
