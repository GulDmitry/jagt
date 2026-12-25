package dev.jagt.orchestrator.adapter.codehost.notes.gitlab;

import static dev.jagt.orchestrator.adapter.codehost.notes.gitlab.GitLabNoteCommands.MARKER;
import static dev.jagt.orchestrator.adapter.codehost.notes.gitlab.GitLabNoteCommands.api;
import static dev.jagt.orchestrator.adapter.codehost.notes.gitlab.GitLabNoteCommands.discussions;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCli;
import dev.jagt.orchestrator.adapter.codehost.cli.gitlab.GitLabCli;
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
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Reads and posts a request's notes through {@code glab}, on the host the address names. */
@Component
public class GitLabNotes implements NotesDriver {

  private final HostCli cli;
  private final GitLabNotePosts posts;

  public GitLabNotes(Processes processes, Reach reach, HostMachine host) {
    cli = GitLabCli.cli(processes, reach, host);
    posts = new GitLabNotePosts(cli);
  }

  @Override
  public Set<String> kinds() {
    return Set.of(GitLabCli.ID);
  }

  @Override
  public Answer<List<ReviewRequest>> awaitingReview(HostSettings host, String remoteUrl) {
    return HostAddress.ofRemote(remoteUrl, "HEAD", host.host().name(), true)
        .map(this::awaitingReviewOf)
        .orElseGet(() -> HostAnswers.notRemote(remoteUrl));
  }

  private Answer<List<ReviewRequest>> awaitingReviewOf(HostAddress address) {
    return HostAnswers.then(
        me(address),
        me ->
            cli.parsed(
                cli.run(
                    address.hostname(),
                    api(
                        address,
                        "/merge_requests?state=opened&per_page=100&reviewer_username="
                            + URLEncoder.encode(me, StandardCharsets.UTF_8))),
                output -> GitLabNoteReplies.awaiting(output, me)));
  }

  @Override
  public Answer<RequestChange> change(HostSettings host, String requestUrl) {
    return HostAddress.ofPipeline(requestUrl, MARKER, true)
        .map(this::changeOf)
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }

  private Answer<RequestChange> changeOf(HostAddress address) {
    return HostAnswers.then(
        cli.parsed(
            cli.run(address.hostname(), api(address, MARKER + address.id())),
            GitLabNoteReplies::described),
        change ->
            cli.parsed(
                    cli.run(address.hostname(), api(address, MARKER + address.id() + "/changes")),
                    GitLabNoteReplies::diff)
                .map(change::withDiff));
  }

  @Override
  public Answer<List<RequestNote>> notes(HostSettings host, String requestUrl) {
    return HostAddress.ofPipeline(requestUrl, MARKER, true)
        .map(address ->
            HostAnswers.then(
                me(address),
                me ->
                    cli.parsed(
                        cli.run(address.hostname(), discussions(address)),
                        output ->
                            GitLabDiscussionReplies.noted(
                                output, me, host.host().review().reviewBots()))))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }

  @Override
  public Answer<String> post(HostSettings host, String requestUrl, NoteDraft draft) {
    return HostAddress.ofPipeline(requestUrl, MARKER, true)
        .map(address -> posts.to(address, draft))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }

  @Override
  public Answer<Map<String, Reaction>> reactions(
      HostSettings host, String requestUrl, List<String> noteIds) {
    return HostAddress.ofPipeline(requestUrl, MARKER, true)
        .map(address -> NoteReads.eachNote(noteIds, id -> reactionOfNote(address, id)))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }

  private Answer<Reaction> reactionOfNote(HostAddress address, String id) {
    return cli.parsed(
        cli.run(
            address.hostname(),
            api(address, MARKER + address.id() + "/notes/" + id + "/award_emoji?per_page=100")),
        GitLabDiscussionReplies::tallied);
  }

  private Answer<String> me(HostAddress address) {
    return cli.parsed(
        cli.run(address.hostname(), List.of("api", "--hostname", address.hostname(), "user")),
        GitLabNoteReplies::username);
  }
}
