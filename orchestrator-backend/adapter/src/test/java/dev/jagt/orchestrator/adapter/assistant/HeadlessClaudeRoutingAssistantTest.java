package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.assistant.TestHeadlessClaudeBuilder.headlessClaude;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.launch.RoutingAnswer;
import dev.jagt.orchestrator.task.launch.RoutingQuestion;
import dev.jagt.orchestrator.task.launch.RulePair;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HeadlessClaudeRoutingAssistantTest {

  private final FakeProcesses runner =
      new FakeProcesses()
          .answering(
              new Processes.Result(0, "{\"structured_output\":{\"project\":\"ledger\"}}", ""));
  private final HeadlessClaudeRoutingAssistant assistant =
      new HeadlessClaudeRoutingAssistant(
          headlessClaude().build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class)));

  @Test
  void asksNothingWhereTheQuestionNamesNoRepository() {
    var answer =
        assistant.routeProject(
            RoutingQuestion.defaults().withItem(TicketFacts.defaults().withKey("ABC-42")),
            "place ABC-42");

    assertThat(answer.facts()).isEmpty();
    assertThat(runner.issued()).isEmpty();
  }

  @Test
  void asksNothingWhereThereIsNoQuestion() {
    var answer = assistant.routeProject(null, "place ABC-42");

    assertThat(answer.facts()).isEmpty();
    assertThat(runner.issued()).isEmpty();
  }

  @Test
  void readsTheRepositoryAndTheRuleOutOfTheStructuredAnswer() {
    runner.answering(
        new Processes.Result(
            0, "{\"structured_output\":{\"project\":\"ledger\",\"rule\":\" invoice sums \"}}", ""));

    var answer =
        assistant.routeProject(
            RoutingQuestion.defaults()
                .withItem(TicketFacts.defaults().withKey("ABC-42").withTitle("VAT is wrong"))
                .withProjects(Map.of("ledger", "invoicing")),
            "place ABC-42");

    assertThat(answer.facts()).contains(new RoutingAnswer("ledger", "invoice sums"));
  }

  @Test
  void asksTheModelThePromptItWasGiven() {
    assistant.routeProject(
        RoutingQuestion.defaults()
            .withItem(TicketFacts.defaults().withKey("ABC-42"))
            .withProjects(Map.of("ledger", "invoicing")),
        "place ABC-42");

    assertThat(runner.command()).contains("place ABC-42");
  }

  @Test
  void asksNothingAboutStaleRuleWhereNoRuleIsWritten() {
    var answer = assistant.staleRule("ABC-42", List.of(), "find the rule");

    assertThat(answer.facts()).isEmpty();
    assertThat(runner.issued()).isEmpty();
  }

  @Test
  void asksNothingAboutStaleRuleWhereAnArgumentIsMissing() {
    var answer = assistant.staleRule(null, List.of("VAT goes to ledger"), "find the rule");

    assertThat(answer.facts()).isEmpty();
    assertThat(runner.issued()).isEmpty();
  }

  @Test
  void namesTheWrittenRuleTheHandPlacementContradicted() {
    runner.answering(
        new Processes.Result(0, "{\"structured_output\":{\"rule\":\"VAT goes to ledger\"}}", ""));

    var answer = assistant.staleRule("ABC-42", List.of("VAT goes to ledger"), "find the rule");

    assertThat(answer.facts()).contains("VAT goes to ledger");
    assertThat(runner.command()).contains("find the rule");
  }

  @Test
  void asksNothingAboutTwinRulesWhereFewerThanTwoAreWritten() {
    var answer = assistant.sameRules(List.of("VAT goes to ledger"), "pair the rules");

    assertThat(answer.facts()).isEmpty();
    assertThat(runner.issued()).isEmpty();
  }

  @Test
  void namesTheKeptWordingAndTheDuplicateOfTwinRules() {
    runner.answering(
        new Processes.Result(
            0,
            "{\"structured_output\":{\"kept\":\"VAT goes to ledger\",\"duplicate\":\"VAT sums"
                + " to ledger\"}}",
            ""));

    var answer =
        assistant.sameRules(List.of("VAT goes to ledger", "VAT sums to ledger"), "pair the rules");

    assertThat(answer.facts()).contains(new RulePair("VAT goes to ledger", "VAT sums to ledger"));
  }
}
