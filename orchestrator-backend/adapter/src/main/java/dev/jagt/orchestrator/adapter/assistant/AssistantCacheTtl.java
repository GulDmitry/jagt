package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.service.IntakeCadence;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The kinds of headless call whose own cadence outlasts the five-minute cache but not an hour: each
 * poll finds its prefix expired at the short TTL, so only the one-hour TTL reads it back.
 */
@Component
@RequiredArgsConstructor
class AssistantCacheTtl {

  static final int SHORT_TTL_MINUTES = 5;
  static final int LONG_TTL_MINUTES = 60;

  private final IntakeCadence intake;

  Set<AssistantCallKind> hourKinds() {
    int cadence = intake.everyMinutes();
    return cadence > SHORT_TTL_MINUTES && cadence <= LONG_TTL_MINUTES
        ? Set.of(AssistantCallKind.INTAKE)
        : Set.of();
  }
}
