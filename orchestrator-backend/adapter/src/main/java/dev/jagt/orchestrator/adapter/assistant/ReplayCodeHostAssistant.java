package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.adapter.replay.RecordedReads;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.CodeHostAssistant;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.review.MergeRequestFacts;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

@Component
@ConditionalOnProperty(name = "orchestrator.agent.cli", havingValue = "replay")
@RequiredArgsConstructor
public class ReplayCodeHostAssistant implements CodeHostAssistant {

  private static final String SEAM = "codehost";

  private final RecordedReads reads;

  @Override
  public Billed<MergeRequestFacts> readMergeRequest(String mrUrl) {
    return HostAnswers.billed(
        SEAM,
        answer(AssistantCallKind.MR_READ, mrUrl).map(HeadlessClaudeCodeHostAssistant::request));
  }

  @Override
  public Billed<ReviewFacts> readReview(String mrUrl) {
    return HostAnswers.billed(
        SEAM,
        answer(AssistantCallKind.REVIEW_SWEEP, mrUrl).map(HeadlessClaudeCodeHostAssistant::review));
  }

  private Answer<JsonNode> answer(AssistantCallKind kind, String ref) {
    Optional<JsonNode> said = reads.answer(kind.name(), ref);
    return said.isEmpty()
        ? Answer.unavailable()
        : HeadlessClaude.reported(new Answer<>(said, TokenUsage.NONE), ref);
  }
}
