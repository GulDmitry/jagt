package dev.jagt.orchestrator.job.stop;

import dev.jagt.orchestrator.port.JobFaults;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.service.stop.StopEndings;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * Runs the project's own command for a task stopped on a red base, off the reconcile tick, one run
 * per task in flight. The stop ends on a run that passes.
 */
@Service
@Slf4j
@RequiredArgsConstructor
class BaseRedRuns {

  private final Verification verification;
  private final StopEndings endings;

  @Qualifier("baseRedRechecks")
  private final Executor executor;

  private final JobFaults faults;
  private final Set<String> inFlight = ConcurrentHashMap.newKeySet();

  boolean start(String taskId, TaskState task) {
    if (!inFlight.add(taskId)) {
      return false;
    }
    try {
      executor.execute(faults.carry(() -> run(taskId, task)));
      return true;
    } catch (RejectedExecutionException rejected) {
      inFlight.remove(taskId);
      log.atWarn()
          .setMessage("base recheck not scheduled")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", Causes.of(rejected))
          .addKeyValue("effect", "the next beat asks again")
          .setCause(rejected)
          .log();
      return false;
    }
  }

  private void run(String taskId, TaskState task) {
    try {
      if (verification.failures(task, () -> {}).isEmpty()) {
        endings
            .endOnVerifyRead(taskId)
            .ifPresent(ended ->
                log.atInfo()
                    .setMessage("stop voided by read")
                    .addKeyValue("task", taskId)
                    .addKeyValue("trigger", ended.trigger())
                    .addKeyValue("ref", "verify command")
                    .log());
      }
    } catch (PortFailure failed) {
      faults.faulted(Causes.of(failed));
      log.atWarn()
          .setMessage("base recheck failed")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", Causes.of(failed))
          .addKeyValue("effect", "the stop stands")
          .setCause(failed)
          .log();
    } finally {
      inFlight.remove(taskId);
    }
  }
}
