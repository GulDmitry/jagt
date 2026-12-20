package dev.jagt.orchestrator.config;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AssistantTurnCapsTest {

  @Test
  void capsTheReviewSweepAtEightTurnsAndNoOtherKindWhereNoneIsSet() {
    AssistantTurnCaps caps = new AssistantTurnCaps(Map.of());

    assertThat(caps.maxTurnsFor(AssistantCallKind.REVIEW_SWEEP)).hasValue(8);
    assertThat(caps.maxTurnsFor(AssistantCallKind.TICKET_READ)).isEmpty();
  }

  @Test
  void capsKindAtTheTurnsTheHumanDeclaredAndLiftsTheCapOfOneDeclaredZero() {
    AssistantTurnCaps caps =
        new AssistantTurnCaps(
            Map.of(AssistantCallKind.TICKET_READ, 3, AssistantCallKind.REVIEW_SWEEP, 0));

    assertThat(caps.maxTurnsFor(AssistantCallKind.TICKET_READ)).hasValue(3);
    assertThat(caps.maxTurnsFor(AssistantCallKind.REVIEW_SWEEP)).isEmpty();
  }
}
