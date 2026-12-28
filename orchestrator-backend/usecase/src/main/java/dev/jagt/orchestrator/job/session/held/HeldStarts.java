package dev.jagt.orchestrator.job.session.held;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.service.launch.pending.PendingStarts;
import dev.jagt.orchestrator.task.launch.PendingStart;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Runs the oldest start a human's command left waiting for memory once one more session fits; the
 * next waits for the next read of the memory. A start that comes to nothing at its late run stays
 * as an interrupted one naming why, since no human is there to read the refusal. A start that
 * faults leaves the next in line its turn in the same run.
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
  public JobOutcome run() {
    List<JobOutcome> faults = new ArrayList<>();
    for (PendingStart start : starts.waiting()) {
      if (gate.shortage().isPresent()) {
        return faults.isEmpty() ? JobOutcome.skipped("a start waits on memory") : faults.getFirst();
      }
      JobOutcome outcome = resume.resume(start);
      if (!(outcome instanceof JobOutcome.Faulted)) {
        return outcome;
      }
      faults.add(outcome);
    }
    return JobOutcome.settled(faults);
  }
}
