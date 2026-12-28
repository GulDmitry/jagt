package dev.jagt.orchestrator.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AgentStatusMessageReproductionTest {

  @ParameterizedTest
  @ValueSource(strings = {"reproduced", "not_reproducible"})
  @Tag("scenario:protocol/a-project-that-reproduces")
  void acceptsReproductionReportFromWorkingSessionWithItsSummary(String outcome) {
    var said =
        new AgentStatusMessage(
            "IN_PROGRESS", "500 on POST /offers, 3 of 3 tries", outcome, null, Map.of());

    assertThat(said.reportViolations(MessageContext.NONE)).isEmpty();
    assertThat(said.accepted(MessageContext.NONE).orElseThrow().claimed())
        .isEqualTo(AgentReport.PLAIN);
  }

  @ParameterizedTest
  @ValueSource(strings = {"reproduced", "not_reproducible"})
  @Tag("scenario:protocol/a-project-that-does-not-reproduce")
  void refusesReproductionReportThatSaysNothing(String outcome) {
    var said = new AgentStatusMessage("IN_PROGRESS", null, outcome, null, Map.of());

    assertThat(said.reportViolations(MessageContext.NONE))
        .singleElement()
        .satisfies(violation -> assertThat(violation.field()).isEqualTo("message"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"reproduced", "not_reproducible"})
  @Tag("scenario:protocol/a-project-that-does-not-reproduce")
  void refusesReproductionReportFromAnyStatusButInProgress(String outcome) {
    var said = new AgentStatusMessage("REVIEW_PENDING", "shown", outcome, null, Map.of());

    assertThat(said.reportViolations(MessageContext.NONE))
        .singleElement()
        .satisfies(violation -> assertThat(violation.field()).isEqualTo("status"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"reproduced", "not_reproducible"})
  @Tag("scenario:protocol/a-project-that-does-not-reproduce")
  void refusesReproductionReportWhereNoProjectReproduces(String outcome) {
    var said = new AgentStatusMessage("IN_PROGRESS", "shown", outcome, null, Map.of());

    assertThat(said.reportViolations(MessageContext.NONE.refusingReproduction()))
        .singleElement()
        .satisfies(violation -> assertThat(violation.field()).isEqualTo("outcome"));
  }

  @Test
  @Tag("scenario:protocol/a-project-that-does-not-reproduce")
  void keepsWaitAllowedWhereNoProjectReproduces() {
    var said =
        new AgentStatusMessage("IN_PROGRESS", "db down: ping db.internal", "wait", null, Map.of());

    assertThat(said.reportViolations(MessageContext.NONE.refusingReproduction())).isEmpty();
  }

  @Test
  @Tag("scenario:task-stops/the-bug-does-not-show")
  void tellsReportThatTheBugDidNotShowFromOneThatDid() {
    var did = new AgentStatusMessage("IN_PROGRESS", "shown", "reproduced", null, Map.of());
    var didNot =
        new AgentStatusMessage("IN_PROGRESS", "no 500", "not_reproducible", null, Map.of());

    assertThat(did.says(OutcomeWords.NOT_REPRODUCIBLE)).isFalse();
    assertThat(didNot.says(OutcomeWords.NOT_REPRODUCIBLE)).isTrue();
  }
}
