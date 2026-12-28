package dev.jagt.orchestrator.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AgentStatusMessageOutcomeTest {

  @Test
  void namesEveryOutcomeWordTheReportKindsSpell() {
    assertThat(AgentStatusMessage.OUTCOMES)
        .containsExactlyInAnyOrder(
            "progress",
            "question",
            "permission",
            "no_changes",
            "no_plan",
            "wait",
            "reproduced",
            "not_reproducible");
  }

  @Test
  void refusesAnOutcomeItDoesNotNameInsteadOfReadingTheMessageInstead() {
    var said = AgentStatusMessage.of("IN_PROGRESS", "still going").withOutcome("done");

    assertThat(said.reportViolations(MessageContext.NONE))
        .extracting(Violation::field)
        .containsExactly("outcome");
  }

  @Test
  void refusesStatusThisMachineDoesNotHave() {
    var said = AgentStatusMessage.of("ALMOST_DONE", "still going");

    assertThat(said.reportViolations(MessageContext.NONE))
        .extracting(Violation::field)
        .containsExactly("status");
  }

  @Test
  void refusesStatusOnlyJagtSetsNamingOnlyTheReportableOnes() {
    var said = AgentStatusMessage.of("DEPLOYED", "landed");

    assertThat(said.reportViolations(MessageContext.NONE))
        .singleElement()
        .satisfies(violation ->
            assertThat(violation.expected())
                .isEqualTo(
                    "one of [PLAN_PENDING, IN_PROGRESS, REVIEW_PENDING, SHIPPING, CI_POLLING,"
                        + " CI_FAILED]"));
  }

  @Test
  void namesEveryBrokenRuleAtOnceSoSenderFixesThemInOneGo() {
    var said =
        new AgentStatusMessage("ALMOST_DONE", "shipped", "done", "git@host:proj.git", Map.of());

    assertThat(said.reportViolations(MessageContext.NONE)).hasSize(3);
  }

  @Test
  void readsAnOutcomeTypedIntoTheMessageAsWordsWhenNoOutcomeFieldWasSent() {
    var said = AgentStatusMessage.of("REVIEW_PENDING", "outcome=question: which branch?");

    Reported accepted = said.accepted(MessageContext.NONE).orElseThrow();
    assertThat(accepted.claimed()).isEqualTo(AgentReport.PLAIN);
    assertThat(accepted.detail()).isEqualTo("outcome=question: which branch?");
  }

  @Test
  void takesWhatTheOutcomeFieldClaimsOverWhatTheMessageOpensWith() {
    var question = AgentStatusMessage.of("REVIEW_PENDING", "which one?").withOutcome(" Question ");
    var none = AgentStatusMessage.of("REVIEW_PENDING", "all handled").withOutcome("no-changes");
    var progress =
        AgentStatusMessage.of("REVIEW_PENDING", "outcome=question: x").withOutcome("progress");

    assertThat(question.accepted(MessageContext.NONE).orElseThrow().claimed())
        .isEqualTo(AgentReport.QUESTION);
    assertThat(none.accepted(MessageContext.NONE).orElseThrow().claimed())
        .isEqualTo(AgentReport.NO_CHANGES);
    assertThat(progress.accepted(MessageContext.NONE).orElseThrow().claimed())
        .isEqualTo(AgentReport.PLAIN);
  }

  @Test
  void acceptsNothingThatBrokeRule() {
    assertThat(AgentStatusMessage.of("ALMOST_DONE", "x").accepted(MessageContext.NONE)).isEmpty();
  }
}
