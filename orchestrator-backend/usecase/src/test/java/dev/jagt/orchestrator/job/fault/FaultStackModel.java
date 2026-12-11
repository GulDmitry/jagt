package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.job.PointSweep;
import dev.jagt.orchestrator.job.master.MasterDeployJob;
import dev.jagt.orchestrator.job.reconcile.ReconcileJob;
import dev.jagt.orchestrator.job.session.WatchdogService;
import dev.jagt.orchestrator.job.tracker.TicketCloseJob;
import dev.jagt.orchestrator.service.RoundOutcome;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.review.ReviewRound;

record FaultStackModel(
    StateService state,
    AgentStatusReports reports,
    StandingClaims claims,
    ReviewRound round,
    RoundOutcome outcome,
    Jobs jobs) {

  record Jobs(
      WatchdogService watchdog,
      ReconcileJob reconcile,
      MasterDeployJob deploy,
      TicketCloseJob close,
      PointSweep points) {}
}
