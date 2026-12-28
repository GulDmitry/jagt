package dev.jagt.orchestrator.task.usage;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.With;
import org.jspecify.annotations.Nullable;

/**
 * What a task has cost: jagt's own metered calls, and what its agent sessions burned. Null until
 * first recorded.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Metered(@Nullable TokenUsage usage, @With @Nullable AgentSpend agentSpend) {

  public static final Metered NONE = new Metered(null, null);

  public Metered plus(TokenUsage added) {
    return new Metered((usage == null ? TokenUsage.NONE : usage).plus(added), agentSpend);
  }
}
