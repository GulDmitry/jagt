package dev.jagt.orchestrator.job.verdict;

import dev.jagt.orchestrator.flow.ReportLandings;
import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.Repos.RecordedRequest;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The claims a Master verdict relays under, so a task that moved on keeps what it moved to. */
@Component
@RequiredArgsConstructor
class MasterClaims {

  private final StandingClaims reports;
  private final AgentStatusReports statusReports;

  /**
   * Back to work in the claim itself, or the session's report is no transition and the verdict
   * reads as this round's.
   */
  StepRelay.Claim reporting(String taskId, TaskState read, AgentReport means, String message) {
    return new StepRelay.Claim(
        SessionStanding.of(read),
        opensTheTurn ->
            reports.reportWhileStanding(
                taskId, read, ReportLandings.relayed(), means, message, opensTheTurn),
        opened -> reports.undoClaim(taskId, read, opened));
  }

  void waitingOnItsRequest(String taskId, RecordedRequest.Recorded request) {
    statusReports.report(
        ReportLandings.readyOnShippedRequest(),
        "reviewer: ready; request holds everything: " + request.url(),
        taskId);
  }

  /** Opens a turn of its own and moves no status; the task as opened lands in {@code after}. */
  StepRelay.Claim opening(String taskId, TaskState task, AtomicReference<TaskState> after) {
    return new StepRelay.Claim(
        SessionStanding.of(task),
        opens ->
            reports.claimWhileStanding(
                taskId,
                task,
                live -> {
                  TaskState opened = opens.apply(live);
                  after.set(opened);
                  return opened;
                }),
        opened -> reports.undoClaim(taskId, task, opened));
  }
}
