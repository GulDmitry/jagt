package technical.maintainability.testability;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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
  @Tag("scenario:judgement-resilience/a-rule-line-a-unit-test-pins")
  void coversRuleLineOfItsRoleByTheDeclaredCheck() {
    String yaml =
        """
        - role: triage
          covers: "You are  read-only"
          test: ReadGateTest#refusesEdit
        - role: master
          covers: "never reply"
          test: ReadGateTest#refusesEdit
        """;

    assertThat(DeclaredBriefChecks.parse(yaml).fragmentsOf("triage"))
        .containsExactly("You are read-only");
  }

  @Test
  @Tag("scenario:judgement-resilience/a-declared-check-names-no-test")
  void namesDeclaredCheckWhoseTestMethodNoTestSourceHolds(@TempDir Path root) throws IOException {
    Path tests = Files.createDirectories(root.resolve("mod/src/test/java"));
    Files.writeString(
        tests.resolve("ReadGateTest.java"), "class ReadGateTest { void refusesEdit() {} }");
    String yaml =
        """
        - {role: triage, covers: a, test: "ReadGateTest#refusesEdit"}
        - {role: triage, covers: b, test: "ReadGateTest#refusesPush"}
        - {role: triage, covers: c, test: "GoneTest#refusesEdit"}
        """;

    assertThat(DeclaredBriefChecks.parse(yaml).unbacked(root))
        .containsExactly(
            "triage/checks: names no test method: ReadGateTest#refusesPush",
            "triage/checks: names no test method: GoneTest#refusesEdit");
  }

  @Test
  void readsNoFragmentFromCaseWithoutCovers() {
    assertThat(BriefRuleCasesFitness.coversOf("case: a plan\nexpect: {}\n")).isEmpty();
  }
}
