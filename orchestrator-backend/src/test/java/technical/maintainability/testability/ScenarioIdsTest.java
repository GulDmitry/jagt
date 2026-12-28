package technical.maintainability.testability;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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
  void knowsTheScenariosOfAnOpenChangeAndNotOfAnArchivedOne(@TempDir Path repository)
      throws IOException {
    Files.createDirectories(repository.resolve("openspec/specs/cap"));
    Files.writeString(repository.resolve("openspec/specs/cap/spec.md"), "#### Scenario: Held\n");
    Files.createDirectories(repository.resolve("openspec/changes/abc-42/specs/cap"));
    Files.writeString(
        repository.resolve("openspec/changes/abc-42/specs/cap/spec.md"), "#### Scenario: Added\n");
    Files.createDirectories(repository.resolve("openspec/changes/archive/old/specs/cap"));
    Files.writeString(
        repository.resolve("openspec/changes/archive/old/specs/cap/spec.md"),
        "#### Scenario: Gone\n");

    assertThat(ScenarioIds.knownWithOpenChanges(repository))
        .containsExactlyInAnyOrder("cap/held", "cap/added");
  }

  @Test
  void takesOnlyScenarioHeadingsOfFourHashes() {
    String spec = "### Requirement: R\n#### Scenario: One\n### Scenario: Not\n#### Scenario: Two\n";

    assertThat(ScenarioIds.idsIn("cap", spec)).isEqualTo(List.of("cap/one", "cap/two"));
  }
}
