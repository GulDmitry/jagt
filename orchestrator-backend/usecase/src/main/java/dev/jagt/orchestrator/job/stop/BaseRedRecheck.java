package dev.jagt.orchestrator.job.stop;

import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.time.Clock;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Decides on the reconcile tick that a task stopped on a red base is due its command again, once
 * per {@link #BEAT} from the stop or the run before, and hands the run to the background. A stop
 * older than {@link #WINDOW} is left to the human.
 */
@Service
@RequiredArgsConstructor
public class BaseRedRecheck {

  static final Duration WINDOW = Duration.ofDays(3);
  static final Duration BEAT = Duration.ofMinutes(15);

  private static final Watch WATCH = Watch.defaults().withStops(StopKind.VERIFY_READ);

  private final StateService state;
  private final Clock clock;
  private final BaseRedRuns runs;

  public void recheck(String taskId) {
    TaskState task = state.task(taskId).filter(WATCH::admits).orElse(null);
    if (task == null) {
      return;
    }
    TaskStop stop = task.work().stop();
    long now = clock.millis();
    if (stop == null || now - stop.at() > WINDOW.toMillis() || !due(task, stop, now)) {
      return;
    }
    if (runs.start(taskId, task)) {
      state.reduce(taskId, (_, current) -> BaseRedBeat.ran(current, now));
    }
  }

  private static boolean due(TaskState task, TaskStop stop, long now) {
    long since = Math.max(stop.at(), BaseRedBeat.lastRun(task));
    return now - since >= BEAT.toMillis();
  }
}
