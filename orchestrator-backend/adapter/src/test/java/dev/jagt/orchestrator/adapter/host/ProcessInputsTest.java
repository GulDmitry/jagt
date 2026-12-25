package dev.jagt.orchestrator.adapter.host;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProcessInputsTest {

  @TempDir private Path dir;

  @Test
  void holdsTheEnvironmentTheProcessWasStartedWith() {
    assertThat(new ProcessInputs().environment()).isEqualTo(System.getenv());
  }

  @Test
  void readsTheWholeFileItIsGiven() throws IOException {
    Path file = Files.writeString(dir.resolve("secret"), "from-file\n");

    assertThat(new ProcessInputs().read(file)).isEqualTo("from-file\n");
  }
}
