package dev.jagt.orchestrator.adapter;

import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;

class ProcessRunnerLiveContractTest extends ProcessRunnerContractTest {

  private final Processes processes = new ProcessRunner(new ChildProcesses());

  @Override
  Processes processes() {
    return processes;
  }
}
