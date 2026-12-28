package dev.jagt.orchestrator.adapter.host;

import dev.jagt.orchestrator.config.source.ConfigInputs;
import dev.jagt.orchestrator.testing.FakeConfigInputs;
import java.nio.file.Path;

class ProcessInputsFakeContractTest extends ProcessInputsContractTest {

  private final FakeConfigInputs inputs = new FakeConfigInputs();

  @Override
  ConfigInputs inputs() {
    return inputs;
  }

  @Override
  Path fileHolding(String content) {
    inputs.holding("held.env", content);
    return Path.of("held.env");
  }
}
