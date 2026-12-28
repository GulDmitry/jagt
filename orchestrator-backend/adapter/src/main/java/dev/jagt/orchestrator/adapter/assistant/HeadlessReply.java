package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.task.usage.TokenUsage;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** A failed call carries no envelope, only its cause: asking again would not mend it. */
record HeadlessReply(@Nullable JsonNode envelope, TokenUsage usage, String cause, int refusals) {

  HeadlessReply(@Nullable JsonNode envelope, TokenUsage usage, String cause) {
    this(envelope, usage, cause, 0);
  }

  HeadlessReply refusedBy(int gate) {
    return new HeadlessReply(envelope, usage, cause, refusals + gate);
  }

  static HeadlessReply failed(TokenUsage usage, String cause) {
    return new HeadlessReply(null, usage, cause);
  }
}
