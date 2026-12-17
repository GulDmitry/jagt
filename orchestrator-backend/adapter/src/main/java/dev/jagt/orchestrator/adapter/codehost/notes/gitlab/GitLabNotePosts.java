package dev.jagt.orchestrator.adapter.codehost.notes.gitlab;

import static dev.jagt.orchestrator.adapter.codehost.notes.gitlab.GitLabNoteCommands.MARKER;
import static dev.jagt.orchestrator.adapter.codehost.notes.gitlab.GitLabNoteCommands.api;
import static dev.jagt.orchestrator.adapter.codehost.notes.gitlab.GitLabNoteCommands.discussions;

import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCli;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.review.NoteDraft;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Posts a note to a request through {@code glab}, as a reply or a new thread. */
@RequiredArgsConstructor
final class GitLabNotePosts {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private final HostCli cli;

  Answer<String> to(HostAddress address, NoteDraft draft) {
    return draft.replyTo().isBlank()
        ? topLevel(address, draft)
        : HostAnswers.then(
            cli.parsed(
                cli.run(address.hostname(), discussions(address)),
                output -> GitLabDiscussionReplies.discussionOf(output, draft.replyTo())),
            discussion ->
                discussion.isBlank()
                    ? Answer.<String>failed(
                        TokenUsage.NONE, "no note " + draft.replyTo() + " on the request")
                    : posted(
                        address,
                        MARKER + address.id() + "/discussions/" + discussion + "/notes",
                        draft));
  }

  private Answer<String> topLevel(HostAddress address, NoteDraft draft) {
    if (!draft.anchor().inline()) {
      return posted(address, MARKER + address.id() + "/notes", draft);
    }
    return HostAnswers.then(
        cli.parsed(
            cli.run(address.hostname(), api(address, MARKER + address.id())),
            GitLabDiscussionReplies::diffRefs),
        refs -> {
          List<String> command =
              new ArrayList<>(api(address, MARKER + address.id() + "/discussions"));
          command.addAll(
              List.of("-X", "POST", "--input", "-", "-H", "Content-Type: application/json"));
          return cli.parsed(
              cli.run(address.hostname(), command, positioned(draft, refs)),
              GitLabDiscussionReplies::firstNoteId);
        });
  }

  private Answer<String> posted(HostAddress address, String path, NoteDraft draft) {
    List<String> command = new ArrayList<>(api(address, path));
    command.addAll(List.of("-X", "POST", "-f", "body=" + draft.body()));
    return cli.parsed(cli.run(address.hostname(), command), GitLabDiscussionReplies::id);
  }

  private static String positioned(NoteDraft draft, JsonNode refs) {
    String file = draft.anchor().file();
    return JSON.writeValueAsString(
        Map.of(
            "body",
            draft.body(),
            "position",
            Map.of(
                "position_type", "text",
                "base_sha", refs.path("base_sha").asString(""),
                "start_sha", refs.path("start_sha").asString(""),
                "head_sha", draft.anchor().headSha(),
                "new_path", file,
                "old_path", file,
                "new_line", draft.anchor().line())));
  }
}
