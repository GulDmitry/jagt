package dev.jagt.orchestrator.job.session;

import dev.jagt.orchestrator.service.TaskLauncher;
import dev.jagt.orchestrator.service.launch.PendingStarts;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.task.launch.PendingStart;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Runs the oldest start a human's command left waiting for memory once one more session fits; the
 * next waits for the next read of the memory.
 */
@Service
@RequiredArgsConstructor
public class HeldStarts {

  private final PendingStarts starts;
  private final StartGate gate;
  private final TaskLauncher launcher;

  public void runWhenRoom() {
    List<PendingStart> waiting = starts.waiting();
    if (!waiting.isEmpty() && gate.shortage().isEmpty()) {
      launcher.resumeStart(waiting.getFirst().key());
    }
  }
}
