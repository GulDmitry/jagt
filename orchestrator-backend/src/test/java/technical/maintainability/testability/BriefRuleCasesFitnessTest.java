package technical.maintainability.testability;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class BriefRuleCasesFitnessTest {

  @Test
  @Tag("scenario:judgement-resilience/a-rule-line-has-no-case")
  void namesRuleLineNoCaseCovers() {
    List<String> lines = List.of("A plan must name its place.", "Plain text.");

    assertThat(BriefRuleCasesFitness.uncovered("master/brief", lines, Set.of("never reply")))
        .containsExactly("master/brief: A plan must name its place.");
  }

  @Test
  void passesRuleLineWhoseFragmentSomeCaseDeclares() {
    List<String> lines = List.of("A plan  must name its place.");

    assertThat(
            BriefRuleCasesFitness.uncovered("master/brief", lines, Set.of("must name its place")))
        .isEmpty();
  }

  @Test
  @Tag("scenario:judgement-resilience/a-fragment-names-no-rule")
  void namesFragmentMatchingNoRuleLineOfTheRole() {
    List<List<String>> texts = List.of(List.of("A plan must name its place.", "Quiet text."));

    assertThat(
            BriefRuleCasesFitness.stale(
                "master", Set.of("must name its place", "Quiet text", "gone words"), texts))
        .containsExactlyInAnyOrder(
            "master/eval: covers names no rule line: Quiet text",
            "master/eval: covers names no rule line: gone words");
  }

  @Test
  void readsCoveredFragmentsOfCaseWithWhitespaceFolded() {
    String yaml =
        "case: a plan\ncovers:\n- \"must  name\\nits place\"\n- never reply\nexpect: {}\n";

    assertThat(BriefRuleCasesFitness.coversOf(yaml))
        .containsExactly("must name its place", "never reply");
  }

  @Test
  void readsNoFragmentFromCaseWithoutCovers() {
    assertThat(BriefRuleCasesFitness.coversOf("case: a plan\nexpect: {}\n")).isEmpty();
  }
}
