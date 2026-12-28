package dev.jagt.orchestrator.adapter.host;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.config.source.ConfigInputs;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

abstract class ProcessInputsContractTest {

  abstract ConfigInputs inputs();

  abstract Path fileHolding(String content) throws IOException;

  @Test
  void readingHeldFileGivesItsContent() throws IOException {
    Path file = fileHolding("ABC-42");

    String content = inputs().read(file);

    assertThat(content).isEqualTo("ABC-42");
  }

  @Test
  void readingFileNobodyHoldsFailsWithIoError() throws IOException {
    Path missing = fileHolding("ABC-42").resolveSibling("absent.env");

    assertThatThrownBy(() -> inputs().read(missing)).isInstanceOf(IOException.class);
  }

  @Test
  void theEnvironmentIsNeverNull() {
    assertThat(inputs().environment()).isNotNull();
  }
}
