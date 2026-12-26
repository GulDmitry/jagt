package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.assistant.HeadlessClaude.DATA_RULE;
import static dev.jagt.orchestrator.service.assistant.prompt.ReadRules.FAILURE;

import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.port.assistant.CodeHostAssistant;
import dev.jagt.orchestrator.protocol.MergeRequestRead;
import dev.jagt.orchestrator.protocol.read.ReviewRead;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.review.MergeRequestFacts;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

@Component
@ConditionalOnExpression(HeadlessClaude.NOT_REPLAYED)
@RequiredArgsConstructor
public class HeadlessClaudeCodeHostAssistant implements CodeHostAssistant {

  /** The sweep makes several code-host calls, not one lookup. */
  private static final Duration REVIEW_TIMEOUT = Duration.ofMinutes(6);

  private static final int MAX_RELAYED = 2000;

  private static final String SEAM = "codehost";

  private final HeadlessClaude claude;

  @Override
  public Billed<MergeRequestFacts> readMergeRequest(String mrUrl) {
    if (mrUrl == null || !mrUrl.startsWith("http")) {
      return Billed.unreadable();
    }
    String prompt =
        "<role>You read one merge/pull request from whichever code host holds it.</role>\n"
            + "<task>Fetch the merge/pull request at "
            + mrUrl
            + " via the matching code-host MCP tools (GitLab MR, GitHub PR, Bitbucket PR —"
            + " whichever the URL points to).</task>\n"
            + "<rules>Return exists=true with its source branch as sourceBranch, the branch it"
            + " merges INTO as targetBranch, and its title."
            + FAILURE
            + DATA_RULE
            + "</rules>\n"
            + "Respond directly, no preamble.";
    return HostAnswers.billed(
        SEAM,
        claude
            .read(prompt, MergeRequestRead.SCHEMA.json(), mrUrl, AssistantCallKind.MR_READ)
            .map(HeadlessClaudeCodeHostAssistant::request));
  }

  @Override
  public Billed<ReviewFacts> readReview(String mrUrl) {
    if (mrUrl == null || !mrUrl.startsWith("http")) {
      return Billed.unreadable();
    }
    String prompt =
        """
        <role>You sweep one merge/pull request for its review state.</role>
        <task>Review sweep of the merge/pull request at %s via the matching code-host MCP tools.</task>
        <steps>
        Take the fewest reads: ONE read of the request WITHOUT its discussion notes, and ONE read of its \
        pipelines. Never read the threads or notes: another reader has them. Never read again a result \
        you already hold: every later turn pays for it again.
        1. Read the request: whether it exists, whether a human reviewer APPROVED it, when it was opened.
        2. LIST this request's pipelines (or its head commit's check runs) with the host's own tool and read \
        the newest one. Its result is the status: never the merge status (mergeable, can_be_merged), never \
        a review bot's verdict.
        3. Only where it failed: find the failing job. A bridge or trigger job is never that job: follow it \
        into the pipeline it started and read the one failing there. Read the error lines of its log.
        4. Where that log only points at an external analysis (a quality gate, a scanner), read its verdict \
        with that tool's own MCP when one is available. Tools an MCP keeps behind a discovery or category \
        tool are yours to activate first.
        </steps>
        <output_format>
        - exists: whether the request is there.
        - approved: true only if the request is actually APPROVED by a human reviewer, not merely mergeable.
        - pipelineStatus: exactly one of success | failed | running | none | unknown; none ONLY when that \
        listing came back EMPTY, and unknown where you could not list them at all.
        - pipelineFailure: where pipelineStatus is unknown, the listing tool's own words for what stopped \
        it. Where it is failed, the failing job's name and the error lines \
        of its log, at most 20 lines, cut to what names the fault; for an external analysis, its project \
        key, then one line per failed condition as "<metric> <actual> / <threshold>". A log or verdict you \
        could not read fails nothing: pipelineFailure is then the job's name and the lines you did read, \
        never a word of your own about what you could not. No timestamps, run ids, URLs or durations: one \
        failure read twice must read the same, or every poll relays a brief the agent has already \
        answered. Empty string in every other case.
        - pipelineUrl: the web address of the newest pipeline from step 2, exactly as the host gives it; \
        empty string where there is none or you could not list them.
        - merged: true only if the host says the request itself is MERGED, however it was merged (merge \
        commit, squash or fast-forward); never for an open or closed one.
        - closed: true only if the host says the request is CLOSED without being merged; never for an \
        open or a merged one.
        - openedAt: the request's OWN creation timestamp as the host reports it (ISO-8601; empty string if \
        it does not say).
        </output_format>
        <examples>
        pipelineFailure (a failed pipeline): "unit-tests\\nCartTest.leavesShippingOutOfTheDiscount: expected \
        60 but was 55"
        </examples>
        <failure>%s The pipelines are the ONE exception to it, and they change nothing about exists: a \
        listing you could not get is pipelineStatus=unknown with failure="" and its cause in pipelineFailure.</failure>
        Respond directly, no preamble.\
        """
            .formatted(mrUrl, (FAILURE + DATA_RULE).strip());
    return HostAnswers.billed(
        SEAM,
        claude
            .read(
                prompt,
                ReviewRead.SCHEMA.json(),
                mrUrl,
                AssistantCallKind.REVIEW_SWEEP,
                REVIEW_TIMEOUT)
            .map(HeadlessClaudeCodeHostAssistant::review));
  }

  static MergeRequestFacts request(JsonNode n) {
    return new MergeRequestFacts(
        n.path("exists").asBoolean(false),
        n.path("sourceBranch").asString(""),
        n.path("targetBranch").asString(""),
        n.path("title").asString(""));
  }

  static ReviewFacts review(JsonNode n) {
    return new ReviewFacts(
        new ReviewFacts.Request(
            n.path("exists").asBoolean(false),
            n.path("approved").asBoolean(false),
            n.path("merged").asBoolean(false),
            n.path("closed").asBoolean(false),
            HostStamp.epochMillis(n.path("openedAt").asString(""))),
        new ReviewFacts.Pipeline(
            n.path("pipelineStatus").asString(""),
            capped(n.path("pipelineFailure").asString("")),
            n.path("pipelineUrl").asString("")),
        new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0));
  }

  /** Relayed into a worktree file, so a host that answered with a whole build log is cut here. */
  private static String capped(String excerpt) {
    String trimmed = excerpt.strip();
    return trimmed.length() <= MAX_RELAYED ? trimmed : trimmed.substring(0, MAX_RELAYED) + "…";
  }
}
