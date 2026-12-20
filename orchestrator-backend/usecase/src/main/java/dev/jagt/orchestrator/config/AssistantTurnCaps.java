package dev.jagt.orchestrator.config;

import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.util.EnumMap;
import java.util.Map;
import java.util.OptionalInt;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "orchestrator.assistant")
public record AssistantTurnCaps(Map<AssistantCallKind, Integer> maxTurnsByKind) {

  public static final int SWEEP_TURNS = 8;

  public AssistantTurnCaps {
    maxTurnsByKind = withDefault(maxTurnsByKind);
  }

  /** The turns one kind of read may take, empty where it has no cap: a declared 0 lifts one. */
  public OptionalInt maxTurnsFor(AssistantCallKind kind) {
    Integer turns = maxTurnsByKind.get(kind);
    return turns == null || turns <= 0 ? OptionalInt.empty() : OptionalInt.of(turns);
  }

  private static Map<AssistantCallKind, Integer> withDefault(
      @Nullable Map<AssistantCallKind, Integer> declared) {
    Map<AssistantCallKind, Integer> turns = new EnumMap<>(AssistantCallKind.class);
    turns.put(AssistantCallKind.REVIEW_SWEEP, SWEEP_TURNS);
    if (declared != null) {
      turns.putAll(declared);
    }
    return Map.copyOf(turns);
  }
}
