package dev.jagt.orchestrator.job.reconcile.exhausted;

import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * The one record of a step whose policy is spent: one error line and one mark, kept while the stop
 * the row wrote stands and forgotten on the read that ends it.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ExhaustedRows {

  private final StateService state;

  public void told(String taskId, ProgressStep step, TaskStop stop) {
    String key = step.id() + ":" + stop.trigger();
    AtomicBoolean first = new AtomicBoolean();
    state.reduce(
        state.canonicalTaskId(taskId),
        (reducer, task) -> {
          if (task.round().toldOrNone().said(ToldOnce.Kind.EXHAUSTED, key)) {
            return task;
          }
          first.set(true);
          return reducer.gates().told(task, ToldOnce.Kind.EXHAUSTED, key);
        });
    if (first.get()) {
      log.atError()
          .setMessage("step policy exhausted")
          .addKeyValue("task", taskId)
          .addKeyValue("step", step.id())
          .addKeyValue("cause", stop.trigger())
          .addKeyValue("said", OneLine.clipped(stop.evidence()))
          .log();
    }
  }

  /** Forgets the mark of a task no stop of its own row holds any more. */
  public void cleared(String taskId) {
    String id = state.canonicalTaskId(taskId);
    if (state.task(id).filter(ExhaustedRows::markedWithoutStop).isEmpty()) {
      return;
    }
    state.reduce(
        id,
        (reducer, task) ->
            markedWithoutStop(task) ? reducer.gates().untold(task, ToldOnce.Kind.EXHAUSTED) : task);
  }

  static boolean markedAndStopped(TaskState task) {
    return marked(task) && task.work().stopped();
  }

  private static boolean markedWithoutStop(TaskState task) {
    return marked(task) && !task.work().stopped();
  }

  private static boolean marked(TaskState task) {
    return task.round().toldOrNone().has(ToldOnce.Kind.EXHAUSTED);
  }
}
