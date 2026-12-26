package dev.jagt.orchestrator.adapter.host;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.observe.Reading;

public final class RunningProcesses {

  private RunningProcesses() {}

  public static Reading<Processes.Running> find(long pid) {
    return ProcessHandle.of(pid)
        .filter(ProcessHandle::isAlive)
        .<Reading<Processes.Running>>map(
            handle -> new Reading.Read<>(new Processes.Running(handle.pid())))
        .orElseGet(Reading.Gone::new);
  }
}
