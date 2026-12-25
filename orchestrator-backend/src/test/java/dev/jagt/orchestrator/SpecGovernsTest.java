package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SpecGovernsTest {

  private static final long UNGOVERNED = 1321;

  @Test
  void everyGlobThatGovernsMatchesFilesOfTheTree() {
    assertThat(SpecGovernGlobs.dangling()).isEmpty();
  }

  @Test
  void theCountOfMainFilesNoSpecGovernsNeitherRisesNorFalls() {
    assertThat(SpecGovernGlobs.ungovernedMainFiles()).isEqualTo(UNGOVERNED);
  }
}
