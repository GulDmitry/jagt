package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.assistant.HeadlessClaude.DATA_RULE;
import static dev.jagt.orchestrator.service.assistant.prompt.ReadRules.FAILURE;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant;
import dev.jagt.orchestrator.protocol.ProjectRead;
import dev.jagt.orchestrator.protocol.RuleRead;
import dev.jagt.orchestrator.protocol.read.JobAnswer;
import dev.jagt.orchestrator.task.launch.RoutingAnswer;
import dev.jagt.orchestrator.task.launch.RoutingQuestion;
import dev.jagt.orchestrator.task.launch.RulePair;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class HeadlessClaudeRoutingAssistant implements RoutingAssistant {

  /** A sweep may read many items. */
  private static final Duration JOB_TIMEOUT = Duration.ofMinutes(10);

  private final HeadlessClaude claude;

  @Override
  public Answer<RoutingAnswer> routeProject(@Nullable RoutingQuestion question, String prompt) {
    if (question == null || !question.answerable()) {
      return Answer.unavailable();
    }
    return claude
        .read(
            prompt,
            ProjectRead.schemaFor(question.projects().keySet()).json(),
            question.item().key(),
            AssistantCallKind.ROUTE)
        .map(n -> new RoutingAnswer(n.path("project").asString(""), n.path("rule").asString("")));
  }

  @Override
  public Answer<String> staleRule(
      @Nullable String ticketKey, @Nullable List<String> rules, String prompt) {
    if (ticketKey == null || rules == null || rules.isEmpty()) {
      return Answer.unavailable();
    }
    return claude
        .read(prompt, RuleRead.schemaFor(rules).json(), ticketKey, AssistantCallKind.ROUTE)
        .map(n -> n.path("rule").asString(""));
  }

  @Override
  public Answer<RulePair> sameRules(List<String> rules, String prompt) {
    if (rules == null || rules.size() < 2) {
      return Answer.unavailable();
    }
    return claude
        .read(
            prompt, RuleRead.pairSchemaFor(rules).json(), "routing memory", AssistantCallKind.ROUTE)
        .map(n -> new RulePair(n.path("kept").asString(""), n.path("duplicate").asString("")));
  }

  @Override
  public Answer<RoutingAssistant.JobReport> ownJob(
      String label, String prompt, List<String> tools) {
    String framed =
        "<role>You run one scheduled job for its owner, with read-only tools.</role>\n"
            + "<task>"
            + prompt
            + "</task>\n"
            + "<output_format>summary: what the owner should read, in a few lines."
            + " notify: true only when the owner must see it now.</output_format>\n"
            + "<rules>Read, never change anything."
            + FAILURE
            + DATA_RULE
            + "</rules>\n"
            + "Respond directly, no preamble.";
    return claude
        .read(
            framed,
            JobAnswer.SCHEMA.json(),
            label,
            AssistantCallKind.CUSTOM_JOB,
            JOB_TIMEOUT,
            McpReads.named(tools))
        .map(said ->
            new RoutingAssistant.JobReport(
                said.path("summary").asString("").strip(), said.path("notify").asBoolean(false)));
  }
}
