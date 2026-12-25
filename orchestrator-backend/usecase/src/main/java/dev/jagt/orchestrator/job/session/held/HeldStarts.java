package dev.jagt.orchestrator.job.session.held;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.service.launch.pending.PendingStarts;
import dev.jagt.orchestrator.task.launch.PendingStart;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Runs the oldest start a human's command left waiting for memory once one more session fits; the
 * next waits for the next read of the memory. A start that comes to nothing at its late run stays
 * as an interrupted one naming why, since no human is there to read the refusal.
 */
@Service
@RequiredArgsConstructor
public class HeldStarts implements BackgroundJob {

  private final PendingStarts starts;
  private final StartGate gate;
  private final HeldStartResume resume;

  @Override
  public String id() {
    return "held-starts";
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public String describe() {
    return "run the oldest start held back for memory once one more session fits";
  }

  @Override
  public Duration every() {
    return Duration.ofSeconds(5);
  }

  @Override
  public void run() {
    List<PendingStart> waiting = starts.waiting();
    if (waiting.isEmpty() || gate.shortage().isPresent()) {
      return;
    }
    resume.resume(waiting.getFirst());
  }
}
