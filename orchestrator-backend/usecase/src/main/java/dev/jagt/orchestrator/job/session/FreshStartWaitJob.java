package dev.jagt.orchestrator.job.session;

import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.service.FreshStarts;
import dev.jagt.orchestrator.service.PartPointing;
import dev.jagt.orchestrator.service.PartRestarts;
import dev.jagt.orchestrator.task.TaskState;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * A fresh session held back for the human's unsent input or open exchange starts once they are seen
 * gone twice running, and a start held for want of memory runs once one more session fits. Each
 * part's window is told which brief is its own, and a part past the context limit starts over.
 */
@Service
@RequiredArgsConstructor
public class FreshStartWaitJob implements TaskJob {

  private final FreshStarts freshStarts;
  private final PartPointing pointing;
  private final PartRestarts restarts;
  private final HeldStarts held;

  @Override
  public String id() {
    return "fresh-start-wait";
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public String describe() {
    return "start the fresh session held back while the human types in or answers inside the"
        + " agent's window; point each part's window at its brief and start a part over past the"
        + " context limit";
  }

  @Override
  public Duration every() {
    return Duration.ofSeconds(2);
  }

  @Override
  public Watch watch() {
    return Watch.defaults().withStops(StopKind.withoutPause());
  }

  @Override
  public void run(String taskId, TaskState task) {
    freshStarts.startWaitingWhenFree(taskId);
    held.runWhenRoom();
    if (!task.gate().parts().isEmpty()) {
      pointing.point(taskId);
      restarts.restartPastLimit(taskId, task);
    }
  }
}
