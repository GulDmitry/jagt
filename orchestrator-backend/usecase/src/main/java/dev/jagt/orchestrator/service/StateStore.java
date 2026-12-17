package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.StateEvents;
import dev.jagt.orchestrator.port.StateEvents.StateWritten;
import dev.jagt.orchestrator.service.StateService.StateFile;
import java.nio.file.Path;
import java.util.function.UnaryOperator;
import tools.jackson.databind.ObjectMapper;

/** The state file read and rewritten one caller at a time, each rewrite published after it. */
final class StateStore {

  private final Object lock = new Object();
  private final StateDisk disk;
  private final StateEvents events;

  StateStore(ObjectMapper mapper, Path stateFile, StateEvents events) {
    disk = new StateDisk(mapper, stateFile);
    this.events = events;
  }

  StateFile read() {
    synchronized (lock) {
      return disk.read();
    }
  }

  void mutate(UnaryOperator<StateFile> mutation) {
    StateFile written;
    StateFile unchanged;
    synchronized (lock) {
      StateFile before = disk.read();
      // The map is mutated in place by the callers' operators, so snapshot BEFORE applying it —
      // otherwise "did anything change?" compares the new state with itself.
      unchanged = new StateFile(before.tasks());
      written = mutation.apply(before);
      if (unchanged.equals(written)) {
        return;
      }
      disk.write(written);
    }
    // outside the lock: a listener must never block a tool call
    events.publish(new StateWritten(unchanged.tasks(), written.tasks()));
  }
}
