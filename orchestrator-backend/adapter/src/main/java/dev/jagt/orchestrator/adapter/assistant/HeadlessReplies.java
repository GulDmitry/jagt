package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Comparator;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What a headless {@code claude -p} run came back with, judged and booked. */
@Component
@RequiredArgsConstructor
@Slf4j
class HeadlessReplies {

  private static final String BUDGET_SUBTYPE = "error_max_budget_usd";

  private final UsageTracker usageTracker;
  private final JsonMapper mapper = new JsonMapper();

  private static long deniedCalls(JsonNode denials, String tool) {
    return denials.valueStream().filter(d -> tool.equals(d.path("tool_name").asString(""))).count();
  }

  private static String costliestModel(JsonNode envelope) {
    return envelope.path("modelUsage").properties().stream()
        .max(Comparator.comparingDouble(entry -> entry.getValue().path("costUSD").asDouble(0)))
        .map(Map.Entry::getKey)
        .orElse("unknown");
  }

  // TokenUsage folds cache writes into fresh input; apart, they show what a warm call re-sends.
  private static void logCacheSplit(
      @Nullable JsonNode envelope, AssistantCallKind kind, String label, CallSizes sizes) {
    if (envelope == null || !envelope.path("usage").isObject()) {
      return;
    }
    JsonNode usage = envelope.path("usage");
    log.atInfo()
        .setMessage("assistant call tokens")
        .addKeyValue("ref", label)
        .addKeyValue("kind", kind)
        .addKeyValue("model", costliestModel(envelope))
        .addKeyValue("turns", envelope.path("num_turns").asLong(0))
        .addKeyValue("fresh", usage.path("input_tokens").asLong(0))
        .addKeyValue("written", usage.path("cache_creation_input_tokens").asLong(0))
        .addKeyValue("cached", usage.path("cache_read_input_tokens").asLong(0))
        .addKeyValue("promptChars", sizes.prompt())
        .addKeyValue("prefixChars", sizes.prefix())
        .addKeyValue("resultChars", sizes.toolResults().getAsInt())
        .log();
  }

  HeadlessReply judged(
      Processes.Result result, AssistantCallKind kind, String label, CallSizes sizes) {
    JsonNode envelope = parseEnvelope(result.stdout(), label);
    // Booked whatever the outcome: a call that errored or came back unusable was still paid for.
    TokenUsage usage = EnvelopeUsage.of(envelope);
    usageTracker.record(kind, usage);
    logCacheSplit(envelope, kind, label, sizes);
    warnIfNoUsage(usage, label);
    warnIfDenied(envelope, label);
    if (envelope != null && BUDGET_SUBTYPE.equals(envelope.path("subtype").asString(""))) {
      return overBudget(envelope, usage, label);
    }
    if (result.exitCode() != 0 || envelope == null) {
      return failedExit(result, envelope, usage, label);
    }
    if (envelope.path("is_error").asBoolean(false)) {
      String cause = ReplyErrors.errorOf(envelope);
      log.atWarn()
          .setMessage("assistant call errored")
          .addKeyValue("ref", label)
          .addKeyValue("cause", ReplyErrors.oneLine(cause))
          .log();
      return HeadlessReply.failed(usage, "errored: " + cause);
    }
    return new HeadlessReply(envelope, usage, "");
  }

  private static void warnIfNoUsage(TokenUsage usage, String label) {
    if (usage.isNone()) {
      log.atWarn()
          .setMessage("assistant call reported no usage")
          .addKeyValue("ref", label)
          .addKeyValue("cause", "no usage block")
          .addKeyValue("effect", "token cost unaccounted")
          .log();
    }
  }

  private static void warnIfDenied(@Nullable JsonNode envelope, String label) {
    JsonNode denials = envelope == null ? null : envelope.path("permission_denials");
    if (denials != null && denials.isArray() && !denials.isEmpty()) {
      log.atWarn()
          .setMessage("assistant tool calls denied")
          .addKeyValue("ref", label)
          .addKeyValue("bash", deniedCalls(denials, "Bash"))
          .addKeyValue("glob", deniedCalls(denials, "Glob"))
          .addKeyValue("grep", deniedCalls(denials, "Grep"))
          .addKeyValue("cause", ReplyErrors.oneLine(denials.toString()))
          .log();
    }
  }

  private static HeadlessReply overBudget(JsonNode envelope, TokenUsage usage, String label) {
    String cause =
        AcceptanceVerdict.SPEND_CEILING + ": " + envelope.path("errors").path(0).asString("");
    log.atError()
        .setMessage("assistant call over budget")
        .addKeyValue("ref", label)
        .addKeyValue("cause", ReplyErrors.oneLine(cause))
        .addKeyValue("effect", "answer discarded")
        .addKeyValue("fix", "orchestrator.assistant.maxCostUsd")
        .log();
    return HeadlessReply.failed(usage, cause);
  }

  private static HeadlessReply failedExit(
      Processes.Result result, @Nullable JsonNode envelope, TokenUsage usage, String label) {
    String cause = ReplyErrors.oneLine(ReplyErrors.failureText(result, envelope));
    log.atWarn()
        .setMessage("assistant call failed")
        .addKeyValue("ref", label)
        .addKeyValue("exit", result.exitCode())
        .addKeyValue("cause", cause)
        .log();
    return HeadlessReply.failed(usage, "exit " + result.exitCode() + ": " + cause);
  }

  private @Nullable JsonNode parseEnvelope(String stdout, String label) {
    if (stdout == null || stdout.isBlank()) {
      return null;
    }
    try {
      return mapper.readTree(stdout);
    } catch (JacksonException e) {
      log.atWarn()
          .setMessage("assistant json unparseable")
          .addKeyValue("ref", label)
          .addKeyValue("cause", e.toString())
          .log();
      return null;
    }
  }
}
