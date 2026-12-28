package dev.jagt.orchestrator.adapter.host;

import dev.jagt.orchestrator.config.source.ConfigInputs;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;

class ProcessInputsLiveContractTest extends ProcessInputsContractTest {

  @TempDir private Path dir;

  @Override
  ConfigInputs inputs() {
    return new ProcessInputs();
  }

  @Override
  Path fileHolding(String content) throws IOException {
    return Files.writeString(dir.resolve("held.env"), content);
  }
}
