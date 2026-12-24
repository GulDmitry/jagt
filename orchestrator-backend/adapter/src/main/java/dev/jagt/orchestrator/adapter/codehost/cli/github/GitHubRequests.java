package dev.jagt.orchestrator.adapter.codehost.cli.github;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.RequestDriver;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCli;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Opens, closes and reads a request through {@code gh}. */
final class GitHubRequests implements RequestDriver {

  private static final String REQUEST_MARKER = "/pull/";
  private static final String THREADS_QUERY =
      "query($owner:String!,$name:String!,$number:Int!,$after:String){viewer{login}"
          + " repository(owner:$owner,name:$name){pullRequest(number:$number)"
          + "{headRefOid reviewThreads(first:100,after:$after){pageInfo{hasNextPage endCursor}"
          + " nodes{id isResolved"
          + " comments(first:100){nodes{databaseId url body author{login}}}}}}}}";
  private static final String RESOLVED_QUERY =
      "query($owner:String!,$name:String!,$number:Int!,$after:String){"
          + "repository(owner:$owner,name:$name){pullRequest(number:$number)"
          + "{reviewThreads(first:100,after:$after){pageInfo{hasNextPage endCursor}"
          + " nodes{isResolved"
          + " comments(first:100){nodes{databaseId}}}}}}}";
  private static final String REQUEST_FIELDS =
      "state,updatedAt,headRefOid,reviewDecision,comments,latestReviews,statusCheckRollup";
  private static final String FINGERPRINT =
      "[.state,.updatedAt,.headRefOid,.reviewDecision,(.comments|length),"
          + "[.latestReviews[]|[.author.login,.state,.submittedAt]],"
          + "[.statusCheckRollup[]|[.name // .context,.status,.conclusion,.state]]]";

  private final HostCli cli;
  private final GitHubReviewThreads reviewThreads;

  GitHubRequests(HostCli cli) {
    this.cli = cli;
    this.reviewThreads = new GitHubReviewThreads(cli);
  }

  @Override
  public Answer<String> closeRequest(HostSettings host, String requestUrl) {
    return HostAddress.ofPipeline(requestUrl, REQUEST_MARKER, false)
        .map(address -> cli.run(address.hostname(), List.of("pr", "close", requestUrl.strip())))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }

  @Override
  public Answer<String> labelRequest(HostSettings host, String requestUrl, List<String> labels) {
    return HostAddress.ofPipeline(requestUrl, REQUEST_MARKER, false)
        .map(address ->
            cli.run(
                address.hostname(),
                List.of("pr", "edit", requestUrl.strip(), "--add-label", String.join(",", labels))))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }

  @Override
  public Answer<String> openRequest(HostSettings host, String remoteUrl, RequestDraft draft) {
    return HostAddress.ofRemote(remoteUrl, draft.branch(), host.host().name(), false)
        .map(address ->
            HostAnswers.then(
                open(address, draft.branch()),
                open ->
                    open.isEmpty()
                        ? cli.run(address.hostname(), create(address, draft))
                            .map(GitHubRequestReplies::lastLine)
                        : new Answer<>(Optional.of(open), TokenUsage.NONE)))
        .orElseGet(() -> HostAnswers.notRemote(remoteUrl));
  }

  @Override
  public Answer<String> openRequestOf(HostSettings host, String remoteUrl, String branch) {
    return HostAddress.ofRemote(remoteUrl, branch, host.host().name(), false)
        .map(address -> open(address, branch))
        .orElseGet(() -> HostAnswers.notRemote(remoteUrl));
  }

  private Answer<String> open(HostAddress address, String branch) {
    return cli.parsed(
        cli.run(
            address.hostname(),
            List.of(
                "pr",
                "list",
                "--head",
                branch,
                "--state",
                "open",
                "--json",
                "url",
                "--limit",
                "1",
                "-R",
                address.repository())),
        GitHubRequestReplies::url);
  }

  private static List<String> create(HostAddress address, RequestDraft draft) {
    List<String> command =
        new ArrayList<>(
            List.of(
                "pr",
                "create",
                "--head",
                draft.branch(),
                "--base",
                draft.target(),
                "--title",
                draft.title(),
                "--body",
                draft.description(),
                "-R",
                address.repository()));
    draft.labels().forEach(label -> command.addAll(List.of("--label", label)));
    return command;
  }

  @Override
  public Answer<OpenThreads> openThreads(HostSettings host, String requestUrl) {
    return HostAddress.ofPipeline(requestUrl, REQUEST_MARKER, false)
        .map(address ->
            reviewThreads.read(
                address, THREADS_QUERY, read -> GitHubRequestReplies.openThreads(read.pages())))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }

  @Override
  public RoundIds roundIds(HostSettings host, String requestUrl) {
    return HostAddress.ofPipeline(requestUrl, REQUEST_MARKER, false)
        .map(address ->
            reviewThreads.read(
                address, THREADS_QUERY, read -> GitHubRounds.roundIds(read.pages(), read.capped())))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl))
        .facts()
        .orElseGet(() -> RoundIds.unread(Observation.Cause.FAILED));
  }

  @Override
  public Answer<List<String>> resolvedNotes(HostSettings host, String requestUrl) {
    return HostAddress.ofPipeline(requestUrl, REQUEST_MARKER, false)
        .map(address ->
            reviewThreads.read(
                address, RESOLVED_QUERY, read -> GitHubRequestReplies.resolved(read.pages())))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }

  @Override
  public Answer<String> requestFingerprint(HostSettings host, String requestUrl) {
    return HostAddress.ofPipeline(requestUrl, REQUEST_MARKER, false)
        .map(address ->
            cli.run(
                address.hostname(),
                List.of(
                    "pr",
                    "view",
                    requestUrl.strip(),
                    "--json",
                    REQUEST_FIELDS,
                    "--jq",
                    FINGERPRINT)))
        .map(read -> read.map(String::strip))
        .orElseGet(() -> HostAnswers.notRequest(requestUrl));
  }
}
