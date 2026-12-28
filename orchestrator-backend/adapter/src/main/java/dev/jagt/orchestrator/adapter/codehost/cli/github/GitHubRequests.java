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
import java.util.List;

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
  private final GitHubRequestOpenings openings;

  GitHubRequests(HostCli cli) {
    this.cli = cli;
    reviewThreads = new GitHubReviewThreads(cli);
    openings = new GitHubRequestOpenings(cli);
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
    return openings.openOrFind(host, remoteUrl, draft);
  }

  @Override
  public Answer<String> openRequestOf(HostSettings host, String remoteUrl, String branch) {
    return openings.openOf(host, remoteUrl, branch);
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
  public Answer<String> requestTitle(HostSettings host, String requestUrl) {
    return HostAddress.ofPipeline(requestUrl, REQUEST_MARKER, false)
        .map(address ->
            cli.run(
                address.hostname(),
                List.of("pr", "view", requestUrl.strip(), "--json", "title", "--jq", ".title")))
        .map(read -> read.map(String::strip))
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
