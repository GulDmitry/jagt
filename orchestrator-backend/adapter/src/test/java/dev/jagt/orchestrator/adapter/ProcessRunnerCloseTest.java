package dev.jagt.orchestrator.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProcessRunnerCloseTest {

  private final ChildProcesses children = new ChildProcesses();

  @Test
  void closingTheRunnerClosesItsChildrenAndEndsTheOneStillRunning() throws Exception {
    Process running;
    try (ProcessRunner runner = new ProcessRunner(children)) {
      running = runner.start(null, List.of("sleep", "30"));
    }

    running.onExit().join();
    assertThat(children.isClosed()).isTrue();
    assertThat(running.isAlive()).isFalse();
  }
}
