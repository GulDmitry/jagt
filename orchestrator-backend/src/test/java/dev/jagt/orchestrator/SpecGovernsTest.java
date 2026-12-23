package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SpecGovernsTest {

  @Test
  void everyGlobThatGovernsMatchesFilesOfTheTree() {
    assertThat(SpecGovernGlobs.dangling()).isEmpty();
  }
}
