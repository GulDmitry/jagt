package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestConfigServiceBuilder.configService;

import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;

class IntakeCadenceLiveContractTest extends IntakeCadenceContractTest {

  @TempDir private Path dir;

  @Override
  IntakeCadence cadence() throws IOException {
    return new ConfiguredIntakeCadence(configService().withRoot(dir).build());
  }
}
