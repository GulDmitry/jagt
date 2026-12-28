package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.config.AssistantTurnCaps;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.util.OptionalInt;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What a kind of headless call is bounded and cached by, answered per kind. */
@Component
@RequiredArgsConstructor
class AssistantCallPolicy {

  private final AssistantTurnCaps turnCaps;
  private final AssistantCacheTtl cacheTtl;

  OptionalInt maxTurnsFor(AssistantCallKind kind) {
    return turnCaps.maxTurnsFor(kind);
  }

  boolean cachesForAnHour(AssistantCallKind kind) {
    return cacheTtl.hourKinds().contains(kind);
  }
}
