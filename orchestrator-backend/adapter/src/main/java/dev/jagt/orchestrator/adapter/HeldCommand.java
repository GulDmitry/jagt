package dev.jagt.orchestrator.adapter;

import dev.jagt.orchestrator.port.host.Processes;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.jspecify.annotations.Nullable;

public final class HeldCommand {

  private final Processes processes;
  private final List<String> command;
  private final AtomicReference<@Nullable Process> held = new AtomicReference<>();

  public HeldCommand(Processes processes, List<String> command) {
    this.processes = processes;
    this.command = List.copyOf(command);
  }

  public synchronized void hold() {
    Process current = held.get();
    if (current != null && current.isAlive()) {
      return;
    }
    held.set(processes.runDetached(null, command));
  }

  public synchronized void release() {
    Process current = held.getAndSet(null);
    if (current != null) {
      current.destroy();
    }
  }
}
