package technical.maintainability.testability;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MasterRulesFitnessTest {

  @Test
  void namesALineWithAnOutcomeWordAndNoFieldOrPressId() {
    List<String> lines = List.of("Only a finding stops a round.", "Quiet text.");

    assertThat(MasterRulesFitness.unruled("brief", lines, Set.of("verdict")))
        .containsExactly("brief: Only a finding stops a round.");
  }

  @Test
  void passesALineNamingAFieldInBackticksWhateverItsOutcomeWord() {
    List<String> lines = List.of("A `verdict` of ready is never given on a stat alone.");

    assertThat(MasterRulesFitness.unruled("brief", lines, Set.of("verdict"))).isEmpty();
  }

  @Test
  void doesNotTakeAFieldNamedOutsideBackticksOrOnlyAsPartOfAnotherToken() {
    List<String> lines = List.of("A verdict must hold.", "A `verdict: sound` plan must hold.");

    assertThat(MasterRulesFitness.unruled("brief", lines, Set.of("verdict"))).hasSize(2);
  }

  @Test
  void readsEveryMoveOfTheCasesAsAPressId() {
    List<String> cases = List.of("## ship", "move: ship", "at: REVIEW_PENDING", "move: add-repo");

    assertThat(MasterRulesFitness.pressIds(cases)).containsExactlyInAnyOrder("ship", "add-repo");
  }
}
