package dev.jagt.orchestrator.adapter.codehost.notes.github;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCli;
import dev.jagt.orchestrator.adapter.codehost.cli.github.GitHubCli;
import dev.jagt.orchestrator.adapter.codehost.notes.NoteReads;
import dev.jagt.orchestrator.adapter.codehost.notes.NotesDriver;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.review.NoteDraft;
import dev.jagt.orchestrator.port.codehost.review.Reaction;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.ReviewRequest;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.Reach;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Reads and posts a request's notes through {@code gh}, on the host the address names. */
@Component
public class GitHubNotes implements NotesDriver {

  private static final String MARKER = "/pull/";

  private final HostCli cli;

  public GitHubNotes(Processes processes, Reach reach, HostMachine host) {
    cli = GitHubCli.cli(processes, reach, host);
  }

  @Override
  public Set<String> kinds() {
    return Set.of(GitHubCli.ID);
  }

  @Override
  public Answer<List<ReviewRequest>> awaitingReview(HostSettings host, String remoteUrl) {
    return HostAddress.ofRemote(remoteUrl, "HEAD", host.host().name(), false)
        .map(address ->
            cli.parsed(
                cli.run(address.hostname(), GitHubNoteCommands.awaitingReview(address)),
                GitHubNoteReplies::awaiting))
        .orElseGet(() -> HostAnswers.notRemote(remoteUrl));
  }

  @Override
  public Answer<RequestChange> change(HostSettings host, String requestUrl) {
    return HostAddress.ofPipeline(requestUrl, MARKER, false)
        .map(address -> changeOf(address, requestUrl))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }

  private Answer<RequestChange> changeOf(HostAddress address, String requestUrl) {
    return HostAnswers.then(
        cli.parsed(
            cli.run(
                address.hostname(),
                List.of(
                    "pr",
                    "view",
                    requestUrl.strip(),
                    "--json",
                    "title,body,baseRefName,headRefOid,state")),
            GitHubNoteReplies::described),
        change ->
            cli.run(address.hostname(), List.of("pr", "diff", requestUrl.strip()))
                .map(change::withDiff));
  }

  @Override
  public Answer<List<RequestNote>> notes(HostSettings host, String requestUrl) {
    return HostAddress.ofPipeline(requestUrl, MARKER, false)
        .map(address -> notesOf(address, host))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }

  private Answer<List<RequestNote>> notesOf(HostAddress address, HostSettings host) {
    return cli.parsed(
        cli.run(address.hostname(), GitHubNoteCommands.notes(address)),
        output -> GitHubNoteReplies.noted(output, host.host().review().reviewBots()));
  }

  @Override
  public Answer<String> post(HostSettings host, String requestUrl, NoteDraft draft) {
    return HostAddress.ofPipeline(requestUrl, MARKER, false)
        .map(address -> postedTo(address, draft))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }

  private Answer<String> postedTo(HostAddress address, NoteDraft draft) {
    String target = GitHubNoteCommands.target(address, draft);
    String prefix = target.startsWith("issues/") ? GitHubNoteCommands.ISSUE_ID : "";
    return cli.parsed(
        cli.run(address.hostname(), GitHubNoteCommands.post(address, draft, target)),
        output -> prefix + GitHubNoteReplies.id(output));
  }

  @Override
  public Answer<Map<String, Reaction>> reactions(
      HostSettings host, String requestUrl, List<String> noteIds) {
    return HostAddress.ofPipeline(requestUrl, MARKER, false)
        .map(address -> reactionsAt(address, noteIds))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }

  private Answer<Map<String, Reaction>> reactionsAt(HostAddress address, List<String> noteIds) {
    return NoteReads.eachNote(
        noteIds,
        id ->
            cli.parsed(
                cli.run(address.hostname(), GitHubNoteCommands.reactions(address, id)),
                GitHubNoteReplies::tallied));
  }
}
