package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.flow.FlowEngine;
import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.PointSweep;
import dev.jagt.orchestrator.job.custom.CustomJob;
import dev.jagt.orchestrator.job.master.MasterDeployJob;
import dev.jagt.orchestrator.job.reconcile.ReconcileJob;
import dev.jagt.orchestrator.job.review.AutoReviewScheduler;
import dev.jagt.orchestrator.job.review.YourMoveJob;
import dev.jagt.orchestrator.job.session.WatchdogService;
import dev.jagt.orchestrator.job.tracker.TicketCloseJob;
import dev.jagt.orchestrator.job.tracker.event.TrackerPostJob;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.review.ReviewRound;
import dev.jagt.orchestrator.service.round.RoundOutcome;
import dev.jagt.orchestrator.service.stop.RoundVerdicts;
import java.util.List;

record FaultStackModel(
    StateService state,
    AgentStatusReports reports,
    StandingClaims claims,
    ReviewRound round,
    RoundOutcome outcome,
    RoundVerdicts verdicts,
    FlowEngine engine,
    Jobs jobs) {

  record Jobs(
      WatchdogService watchdog,
      ReconcileJob reconcile,
      MasterDeployJob deploy,
      TicketCloseJob close,
      Outward outward,
      PointSweep points,
      Polled polled,
      List<BackgroundJob> served) {}

  /** The jobs that send something out on their own clock. */
  record Outward(TrackerPostJob trackerPosts, CustomJob custom) {}

  record Polled(AutoReviewScheduler autoReview, YourMoveJob yourMove) {}
}
