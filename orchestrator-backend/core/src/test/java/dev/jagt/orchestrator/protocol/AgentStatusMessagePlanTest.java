package dev.jagt.orchestrator.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AgentStatusMessagePlanTest {

  @Test
  void acceptsNoPlanFromAnAutoplanTaskAndReportsIt() {
    var said = new AgentStatusMessage("IN_PROGRESS", "touches one file", "no_plan", null, Map.of());

    assertThat(
            said.reportViolations(new MessageContext(List.of("api"), false, java.util.List.of())))
        .isEmpty();
    assertThat(said.accepted(MessageContext.NONE).orElseThrow().noPlan()).isTrue();
  }

  @Test
  void refusesNoPlanForTaskOpenedInPlanMode() {
    var said = new AgentStatusMessage("IN_PROGRESS", "touches one file", "no_plan", null, Map.of());

    assertThat(said.reportViolations(new MessageContext(List.of("api"), true, java.util.List.of())))
        .singleElement()
        .satisfies(violation -> assertThat(violation.field()).isEqualTo("outcome"));
  }

  @Test
  void refusesNoPlanFromAnyStatusButInProgress() {
    var said =
        new AgentStatusMessage("REVIEW_PENDING", "touches one file", "no_plan", null, Map.of());

    assertThat(said.reportViolations(MessageContext.NONE))
        .singleElement()
        .satisfies(violation -> assertThat(violation.field()).isEqualTo("status"));
  }
}
