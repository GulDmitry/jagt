package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class SourceRootsTest {

  @Test
  void buildLogicMainAndTestSourceSetsAreInScope() {
    assertThat(SourceRoots.ROOTS)
        .contains(Path.of("build-logic/src/main/java"), Path.of("build-logic/src/test/java"));
  }
}
