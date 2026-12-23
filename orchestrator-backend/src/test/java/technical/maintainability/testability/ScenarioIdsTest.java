package technical.maintainability.testability;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ScenarioIdsTest {

  @Test
  void idIsCapabilityAndSlugOfTitle() {
    String spec = "#### Scenario: A change without a proposal\n- **WHEN** x\n";

    assertThat(ScenarioIds.idsIn("spec-changes", spec))
        .containsExactly("spec-changes/a-change-without-a-proposal");
  }

  @Test
  void slugKeepsDigitsAndCollapsesOtherCharactersToOneDash() {
    assertThat(ScenarioIds.slug("A `Defect-family` fix: 2 trailers!"))
        .isEqualTo("a-defect-family-fix-2-trailers");
  }

  @Test
  void takesOnlyScenarioHeadingsOfFourHashes() {
    String spec = "### Requirement: R\n#### Scenario: One\n### Scenario: Not\n#### Scenario: Two\n";

    assertThat(ScenarioIds.idsIn("cap", spec)).isEqualTo(List.of("cap/one", "cap/two"));
  }
}
