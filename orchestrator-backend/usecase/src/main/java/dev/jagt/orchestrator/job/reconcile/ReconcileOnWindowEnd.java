package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.job.scheduler.JobScheduler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Runs the reconcile job at once where a session host says a window ended. */
@Service
@RequiredArgsConstructor
@Slf4j
public class ReconcileOnWindowEnd {

  private final JobScheduler scheduler;
  private final ReconcileJob reconcile;

  public void windowEnded(String session) {
    try {
      scheduler.runNow(reconcile.id());
    } catch (IllegalStateException _) {
      log.atDebug()
          .setMessage("reconcile run skipped")
          .addKeyValue("session", session)
          .addKeyValue("reason", "running")
          .log();
    }
  }
}
