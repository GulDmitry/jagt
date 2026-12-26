package dev.jagt.orchestrator.service.assistant;

import dev.jagt.orchestrator.port.agent.mcp.McpHealth;
import dev.jagt.orchestrator.port.agent.mcp.McpVerdict;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.protocol.MergeRequestRead;
import dev.jagt.orchestrator.protocol.read.RetryPolicy;
import dev.jagt.orchestrator.protocol.read.ReviewRead;
import dev.jagt.orchestrator.service.assistant.retry.PaidRead;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.review.MergeRequestFacts;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Optional;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Where the facts of a review request come from: the headless assistant, reading the host through
 * the MCP tools of whoever runs jagt.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class ReviewReader {

  private final Assistants assistants;
  private final McpHealth mcp;
  private final UsageTracker usage;
  private final RetryPolicy policy;

  /** The review round for {@code reviewRequestUrl}; any paid read is charged to {@code taskId}. */
  public Answer<ReviewFacts> read(String taskId, String reviewRequestUrl) {
    var answer =
        PaidRead.untilWithoutViolations(
            policy,
            reviewRequestUrl,
            Billed.unreadable(),
            _ -> assistants.codeHost().readReview(reviewRequestUrl),
            ReviewRead::violations);
    // Charged even when the read came back empty: every call was paid for either way.
    usage.chargeTask(taskId, answer.usage());
    return new Answer<>(
        paidRead(answer.facts(), facts -> facts.request().exists(), reviewRequestUrl),
        answer.usage(),
        answer.failure(),
        answer.refused());
  }

  /**
   * The branches and title of an open request. The cost is RETURNED rather than charged: the source
   * branch this read produces IS the task, so there is nothing to attribute it to yet.
   */
  public Answer<MergeRequestFacts> readRequest(String reviewRequestUrl) {
    var answer =
        PaidRead.untilUsable(
            policy,
            reviewRequestUrl,
            Billed.unreadable(),
            _ -> assistants.codeHost().readMergeRequest(reviewRequestUrl),
            MergeRequestRead::violations,
            facts -> MergeRequestRead.violations(facts).isEmpty());
    return new Answer<>(
        paidRead(answer.facts(), MergeRequestFacts::exists, reviewRequestUrl),
        answer.usage(),
        answer.failure(),
        answer.refused());
  }

  public void charge(String taskId, TokenUsage usage) {
    this.usage.chargeTask(taskId, usage);
  }

  /**
   * A paid read answering "no such request" is either the truth or a read with no tool to read it
   * with, so the CLI is asked which of its MCP servers are down.
   */
  private <T> Optional<T> paidRead(Optional<T> facts, Predicate<T> exists, String url) {
    if (facts.isPresent() && !exists.test(facts.get())) {
      McpVerdict verdict = mcp.verdict();
      log.atWarn()
          .setMessage("read says not found")
          .addKeyValue("ref", url)
          .addKeyValue("cause", "exists=false")
          .addKeyValue("mcp", mcpWord(verdict))
          .addKeyValue("servers", String.join(", ", verdict.servers()))
          .log();
    }
    return facts;
  }

  private static String mcpWord(McpVerdict verdict) {
    return switch (verdict.state()) {
      case DOWN -> "down";
      case NONE_DOWN -> "none-reported";
      case NONE_NAMED -> "none-named";
      case UNKNOWN -> "unknown";
    };
  }
}
