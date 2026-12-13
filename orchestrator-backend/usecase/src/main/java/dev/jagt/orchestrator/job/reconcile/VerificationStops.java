package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class VerificationStops {

  private static final int MAX_FILES = 10;

  private final Verification verification;
  private final TaskStops stops;
  private final StateService state;

  void stopOnRepeat(String taskId) {
    state.task(taskId).ifPresent(task -> stopOnRepeat(taskId, task));
  }

  private void stopOnRepeat(String taskId, TaskState task) {
    List<String> base =
        verification.failingOutsideTheDiff(
            task, task.round().toldOrNone().valueOf(ToldOnce.Kind.VERIFY_OUTPUT));
    if (base.isEmpty()) {
      stops.stop(
          taskId,
          TaskStop.Trigger.UNCHANGED_FAILURE,
          "handed back the tree its verification failed on: "
              + standing(task)
              + failedOutput(task));
      return;
    }
    String more = base.size() > MAX_FILES ? ", +" + (base.size() - MAX_FILES) + " more" : "";
    stops.stop(
        taskId,
        TaskStop.Trigger.BASE_RED,
        "verification fails only in files the task did not change: "
            + String.join(", ", base.stream().limit(MAX_FILES).toList())
            + more
            + failedOutput(task));
  }

  private static String failedOutput(TaskState task) {
    String output = task.round().toldOrNone().valueOf(ToldOnce.Kind.VERIFY_OUTPUT);
    return output.isEmpty() ? "" : "\n" + output;
  }

  private static String standing(TaskState task) {
    String probes =
        task.gate().probes().stream()
            .filter(Probe::failed)
            .map(Probe::toString)
            .collect(Collectors.joining("; "));
    return probes.isEmpty() ? "the project's verify command" : probes;
  }
}
