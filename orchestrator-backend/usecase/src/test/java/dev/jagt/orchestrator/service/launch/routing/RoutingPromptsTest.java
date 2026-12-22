package dev.jagt.orchestrator.service.launch.routing;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.launch.RoutingQuestion;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RoutingPromptsTest {

  @Test
  void listsEachRepositoryTheRulesAndThePrecedentsInTheRoutePrompt() {
    String rules =
        """
        Rules this install has written, which outrank everything above:
        VAT goes to ledger
        """;
    String precedents =
        """
        Items finished before, and the repository each was done in:
        ABC-7 was done in ledger
        """;

    String prompt =
        RoutingPrompts.route(
            RoutingQuestion.defaults()
                .withItem(TicketFacts.defaults().withKey("ABC-42").withTitle("VAT is wrong"))
                .withProjects(Map.of("ledger", "invoicing"))
                .withRules(List.of("VAT goes to ledger"))
                .withPrecedents(List.of("ABC-7 was done in ledger")));

    assertThat(prompt)
        .contains("The item is \"ABC-42 — VAT is wrong\"")
        .contains("- ledger: invoicing")
        .contains(rules)
        .contains(precedents);
  }

  @Test
  void leavesTheRuleAndPrecedentSectionsOutWhereThereAreNone() {
    String prompt =
        RoutingPrompts.route(
            RoutingQuestion.defaults()
                .withItem(TicketFacts.defaults().withKey("ABC-42").withTitle("VAT is wrong"))
                .withProjects(Map.of("ledger", "invoicing")));

    assertThat(prompt)
        .doesNotContain("Rules this install has written")
        .doesNotContain("Items finished before");
  }

  @Test
  void namesTheItemTheRepositoryAndTheRulesInTheStaleRulePrompt() {
    String prompt =
        RoutingPrompts.staleRule(
            "ABC-42", "shop", List.of("VAT goes to ledger", "tax goes to shop"));

    assertThat(prompt)
        .contains("work item ABC-42 in the repository 'shop'")
        .contains("VAT goes to ledger\ntax goes to shop\n");
  }

  @Test
  void listsEveryRuleInTheTwinRulesPrompt() {
    String prompt = RoutingPrompts.sameRules(List.of("VAT goes to ledger", "VAT sums to ledger"));

    assertThat(prompt).contains("VAT goes to ledger\nVAT sums to ledger\n");
  }
}
