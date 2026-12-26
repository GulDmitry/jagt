package dev.jagt.orchestrator.job.tracker;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Work jagt takes off the tracker without being asked. The trigger is the tracker's own stage,
 * checked against the facts read back off the item; nothing here judges what an item MEANS.
 */
@Service
@RequiredArgsConstructor
public class IntakeJob implements BackgroundJob {

  private final ConfigService configService;
  private final IntakeQueue queue;
  private final IntakeStart starts;
  private final IntakeScreen screen;

  @Override
  public String id() {
    return "intake";
  }

  @Override
  public Serves serves() {
    return Serves.TRACKER;
  }

  @Override
  public String describe() {
    return "start a task on every item the tracker says is ready for one";
  }

  @Override
  public Duration every() {
    return Duration.ofMinutes(configService.load().tracker().everyMinutesOrDefault());
  }

  @Override
  public JobOutcome run() {
    TrackerConfig tracker = configService.load().tracker();
    if (!tracker.modeOrOff().takes() || !tracker.missing().isEmpty()) {
      return JobOutcome.skipped("the tracker does not take items");
    }
    // Stamped as the tracker's so the record says who chose each repository, which is what a later
    // routing may learn from and what it must not.
    for (IntakeCandidates.Ready ready : queue.waiting(tracker).orElse(List.of())) {
      if (screen.holdsBack(ready.item())) {
        continue;
      }
      JobOutcome started = OriginContext.as(ActionOrigin.TRACKER, () -> starts.start(ready));
      if (!(started instanceof JobOutcome.Ran)) {
        return started;
      }
    }
    return JobOutcome.ran();
  }
}
