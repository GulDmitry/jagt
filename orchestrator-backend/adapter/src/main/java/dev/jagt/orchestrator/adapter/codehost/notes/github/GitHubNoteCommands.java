package dev.jagt.orchestrator.adapter.codehost.notes.github;

import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.port.codehost.review.NoteDraft;
import java.util.ArrayList;
import java.util.List;

/** The {@code gh} commands that read and post a request's notes. */
final class GitHubNoteCommands {

  static final String ISSUE_ID = "issue-";
  private static final String NOTES_QUERY =
      "query($owner:String!,$name:String!,$number:Int!){viewer{login}"
          + " repository(owner:$owner,name:$name){pullRequest(number:$number){"
          + "comments(first:100){nodes{databaseId body author{login __typename}}}"
          + " reviewThreads(first:100){nodes{id isResolved comments(first:100){nodes{"
          + "databaseId body path author{login __typename}}}}}}}}";

  private GitHubNoteCommands() {}

  static List<String> awaitingReview(HostAddress address) {
    return List.of(
        "pr",
        "list",
        "--search",
        "review-requested:@me",
        "--state",
        "open",
        "--json",
        "url,title,author,headRefOid",
        "--limit",
        "100",
        "-R",
        address.repository());
  }

  static List<String> notes(HostAddress address) {
    return List.of(
        "api",
        "graphql",
        "--hostname",
        address.hostname(),
        "-f",
        "query=" + NOTES_QUERY,
        "-f",
        "owner=" + address.project().split("/", 2)[0],
        "-f",
        "name=" + address.project().substring(address.project().indexOf('/') + 1),
        "-F",
        "number=" + address.id());
  }

  static String target(HostAddress address, NoteDraft draft) {
    if (inline(draft)) {
      return "pulls/" + address.id() + "/comments";
    }
    if (draft.replyTo().isBlank() || draft.replyTo().startsWith(ISSUE_ID)) {
      return "issues/" + address.id() + "/comments";
    }
    return "pulls/" + address.id() + "/comments/" + draft.replyTo() + "/replies";
  }

  static List<String> post(HostAddress address, NoteDraft draft, String target) {
    List<String> command = new ArrayList<>(List.of("api", "--hostname", address.hostname()));
    command.addAll(List.of("-X", "POST", "repos/" + address.project() + "/" + target));
    command.addAll(List.of("-f", "body=" + draft.body()));
    if (inline(draft)) {
      command.addAll(
          List.of(
              "-f", "commit_id=" + draft.anchor().headSha(),
              "-f", "path=" + draft.anchor().file(),
              "-F", "line=" + draft.anchor().line(),
              "-f", "side=RIGHT"));
    }
    return command;
  }

  static List<String> reactions(HostAddress address, String noteId) {
    String comments = noteId.startsWith(ISSUE_ID) ? "issues/comments/" : "pulls/comments/";
    return List.of(
        "api",
        "--hostname",
        address.hostname(),
        "repos/"
            + address.project()
            + "/"
            + comments
            + noteId.replace(ISSUE_ID, "")
            + "/reactions?per_page=100");
  }

  private static boolean inline(NoteDraft draft) {
    return draft.replyTo().isBlank() && draft.anchor().inline();
  }
}
