package dev.jagt.gradle.testsfor;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ScenariosTest {

  @Test
  void idIsCapabilityAndSlugOfTitle() {
    String spec = "#### Scenario: A `Defect-family` fix: 2 trailers!\n";

    assertThat(Scenarios.idsIn("spec-changes", spec))
        .containsExactly("spec-changes/a-defect-family-fix-2-trailers");
  }

  @Test
  void readsCapabilityOfOpenAndArchivedDeltaOnly() {
    assertThat(Scenarios.capabilityOfDelta("openspec/changes/abc-42/specs/board/spec.md"))
        .contains("board");
    assertThat(
            Scenarios.capabilityOfDelta(
                "openspec/changes/archive/2026-12-23-abc-42/specs/board/spec.md"))
        .contains("board");
    assertThat(Scenarios.capabilityOfDelta("openspec/specs/board/spec.md")).isEmpty();
  }
}
