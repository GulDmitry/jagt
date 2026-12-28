package dev.jagt.orchestrator.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AgentStatusMessageReportReasonTest {

  @Test
  void refusesReportGivingNoReason() {
    var said = AgentStatusMessage.of("IN_PROGRESS", "working");

    assertThat(said.violations(MessageContext.NONE))
        .extracting(Violation::field)
        .containsExactly("why");
  }

  @Test
  void refusesReasonLongerThanOneSentenceNamingTheLimit() {
    var said =
        new AgentStatusMessage(
            "IN_PROGRESS",
            "working",
            null,
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            Blocked.none(),
            "the human asked for the billing repository because the invoice export reads it, and"
                + " the change crosses both sides of the contract",
            Map.of());

    assertThat(said.violations(MessageContext.NONE))
        .singleElement()
        .satisfies(
            violation -> assertThat(violation).hasToString("why: at most 120 characters, not 129"));
  }

  @Test
  void acceptsReportWithItsReason() {
    var said =
        new AgentStatusMessage(
            "REVIEW_PENDING",
            "done",
            null,
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            Blocked.none(),
            "work done, tests green, ready for review",
            Map.of());

    assertThat(said.violations(MessageContext.NONE)).isEmpty();
  }

  @Test
  void refusesTheFirstReportThatLeavesOutSwitchThatIsOn() {
    var said =
        new AgentStatusMessage(
            "IN_PROGRESS",
            "working",
            null,
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            Blocked.none(),
            "starting work",
            Map.of());

    assertThat(
            said.violations(
                MessageContext.NONE.withSwitchesOn(List.of("visualize")).withFirstReport(true)))
        .extracting(Violation::field)
        .containsExactly("switches");
  }

  @Test
  void acceptsTheFirstReportWhenNoSwitchIsOwed() {
    var said =
        new AgentStatusMessage(
            "IN_PROGRESS",
            "working",
            null,
            new AgentStatusMessage.Request(null, Map.of()),
            null,
            Blocked.none(),
            "starting work",
            Map.of());

    assertThat(said.violations(MessageContext.NONE)).isEmpty();
  }
}
