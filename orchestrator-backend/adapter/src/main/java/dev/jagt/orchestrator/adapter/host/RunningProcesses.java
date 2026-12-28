package dev.jagt.orchestrator.adapter.host;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.Optional;

/** The machine's process table, read by id: the only place a caller meets a handle. */
public final class RunningProcesses {

  private RunningProcesses() {}

  public static Reading<Processes.Running> find(long pid) {
    return handle(pid)
        .filter(ProcessHandle::isAlive)
        .<Reading<Processes.Running>>map(
            handle -> new Reading.Read<>(new Processes.Running(handle.pid())))
        .orElseGet(Reading.Gone::new);
  }

  /** The process of that id, running or not yet reaped; none where the table holds no such id. */
  public static Optional<ProcessHandle> handle(long pid) {
    return ProcessHandle.of(pid);
  }
}
