package dev.jagt.orchestrator.job.reconcile;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.scheduler.JobScheduler;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ReconcileOnWindowEndTest {

  private final JobScheduler scheduler = mock(JobScheduler.class);
  private final ReconcileJob reconcile = mock(ReconcileJob.class);
  private final ReconcileOnWindowEnd onWindowEnd = new ReconcileOnWindowEnd(scheduler, reconcile);

  ReconcileOnWindowEndTest() {
    when(reconcile.id()).thenReturn("reconcile");
  }

  @Test
  @Tag("scenario:session-host/a-herdr-pane-exits-or-closes")
  void runsTheReconcileJobAtOnceWhereTheWindowEnds() {
    onWindowEnd.windowEnded("jagt");

    verify(scheduler).runNow("reconcile");
  }

  @Test
  @Tag("scenario:session-host/a-herdr-pane-exits-or-closes")
  void leavesTheRunningReconcileJobToItsOwnRead() {
    doThrow(new IllegalStateException("'reconcile' is running now"))
        .when(scheduler)
        .runNow("reconcile");

    assertThatCode(() -> onWindowEnd.windowEnded("jagt")).doesNotThrowAnyException();
  }
}
