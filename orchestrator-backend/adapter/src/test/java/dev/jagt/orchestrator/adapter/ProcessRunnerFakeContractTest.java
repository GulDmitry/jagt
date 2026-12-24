package dev.jagt.orchestrator.adapter;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.host.Processes.Result;
import dev.jagt.orchestrator.testing.FakeCommands;

class ProcessRunnerFakeContractTest extends ProcessRunnerContractTest {

  private final Processes processes =
      new FakeCommands()
          .answering(PRINTING_HI, new Result(0, "hi", ""))
          .answering(FAILING, new Result(3, "", "bad"))
          .answering(LINGERING, new Result(0, "", ""));

  @Override
  Processes processes() {
    return processes;
  }
}
