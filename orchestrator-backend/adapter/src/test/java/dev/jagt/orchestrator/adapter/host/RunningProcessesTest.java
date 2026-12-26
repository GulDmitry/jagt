package dev.jagt.orchestrator.adapter.host;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.observe.Reading;
import org.junit.jupiter.api.Test;

class RunningProcessesTest {

  @Test
  void readsTheProcessThatRuns() {
    long self = ProcessHandle.current().pid();

    assertThat(RunningProcesses.find(self))
        .isEqualTo(new Reading.Read<>(new Processes.Running(self)));
  }

  @Test
  void findsNoProcessForAnIdNobodyHolds() {
    assertThat(RunningProcesses.find(999_999_999L)).isEqualTo(new Reading.Gone<>());
  }

  @Test
  void handsOutTheHandleOfTheProcessThatRuns() {
    long self = ProcessHandle.current().pid();

    assertThat(RunningProcesses.handle(self).map(ProcessHandle::pid)).hasValue(self);
  }

  @Test
  void handsOutNoHandleForAnIdNobodyHolds() {
    assertThat(RunningProcesses.handle(999_999_999L)).isEmpty();
  }
}
