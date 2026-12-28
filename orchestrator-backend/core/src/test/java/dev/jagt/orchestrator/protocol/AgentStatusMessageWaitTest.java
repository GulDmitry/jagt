package dev.jagt.orchestrator.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AgentStatusMessageWaitTest {

  @Test
  void acceptsWaitFromWorkingSessionNamingWhatIsDown() {
    var said =
        new AgentStatusMessage("IN_PROGRESS", "db down: ping db.internal", "wait", null, Map.of());

    assertThat(said.reportViolations(MessageContext.NONE)).isEmpty();
    assertThat(said.accepted(MessageContext.NONE).orElseThrow().claimed())
        .isEqualTo(AgentReport.WAIT);
  }

  @Test
  void refusesWaitThatNamesNothing() {
    var said = new AgentStatusMessage("IN_PROGRESS", null, "wait", null, Map.of());

    assertThat(said.reportViolations(MessageContext.NONE))
        .singleElement()
        .satisfies(violation -> assertThat(violation.field()).isEqualTo("message"));
  }

  @Test
  void refusesQuestionThatAsksNothing() {
    var said = new AgentStatusMessage("REVIEW_PENDING", null, "question", null, Map.of());

    assertThat(said.reportViolations(MessageContext.NONE))
        .singleElement()
        .satisfies(violation -> assertThat(violation.field()).isEqualTo("message"));
  }

  @Test
  void refusesWaitFromAnyStatusButInProgress() {
    var said =
        new AgentStatusMessage(
            "REVIEW_PENDING", "db down: ping db.internal", "wait", null, Map.of());

    assertThat(said.reportViolations(MessageContext.NONE))
        .singleElement()
        .satisfies(violation -> assertThat(violation.field()).isEqualTo("status"));
  }

  @Test
  void refusesWaitWhereNothingWaits() {
    var said =
        new AgentStatusMessage("IN_PROGRESS", "db down: ping db.internal", "wait", null, Map.of());

    assertThat(said.reportViolations(MessageContext.NONE.refusingWaits()))
        .singleElement()
        .satisfies(violation -> assertThat(violation.field()).isEqualTo("outcome"));
  }
}
