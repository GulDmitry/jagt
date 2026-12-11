package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.task.usage.TokenUsage;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** The token usage a headless {@code claude -p} envelope reports. */
final class EnvelopeUsage {

  private EnvelopeUsage() {}

  /**
   * Fresh input = prompt + cache WRITES, both billed at input rates; cache reads count apart, being
   * cheaper.
   */
  static TokenUsage of(@Nullable JsonNode envelope) {
    if (envelope == null) {
      return TokenUsage.NONE;
    }
    JsonNode usage = envelope.path("usage");
    if (usage.isMissingNode() || !usage.isObject()) {
      return TokenUsage.NONE;
    }
    long fresh =
        usage.path("input_tokens").asLong(0) + usage.path("cache_creation_input_tokens").asLong(0);
    long cached = usage.path("cache_read_input_tokens").asLong(0);
    long output = usage.path("output_tokens").asLong(0);
    TokenUsage call =
        envelope.has("total_cost_usd")
            ? TokenUsage.ofCall(fresh, cached, output, envelope.path("total_cost_usd").asDouble(0))
            : TokenUsage.ofUnpricedCall(fresh, cached, output);
    return usage.has("cache_read_input_tokens") ? call.asStart() : call;
  }
}
