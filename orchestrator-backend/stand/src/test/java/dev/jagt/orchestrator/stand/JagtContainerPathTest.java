package dev.jagt.orchestrator.stand;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class JagtContainerPathTest {

  @Test
  void composeFilePutsTheRootsBinFirstOnTheContainersPath() throws Exception {
    String compose = Files.readString(Path.of("src", "stand", "compose", "compose.stand.yml"));

    assertThat(compose).contains("$$ORCHESTRATOR_ROOT/bin:$$PATH");
  }
}
