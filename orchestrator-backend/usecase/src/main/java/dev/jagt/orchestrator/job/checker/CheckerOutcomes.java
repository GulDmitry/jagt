package dev.jagt.orchestrator.job.checker;

import dev.jagt.orchestrator.config.role.RoleDefinition;
import dev.jagt.orchestrator.flow.ReportLandings;
import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.StopDoors;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.acceptance.AcceptanceDecline;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.acceptance.AcceptanceQuestion;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Step;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * What a finished check does to the task: rows not met go back as a round, unprovable ones to the
 * human.
 */
@Slf4j
@RequiredArgsConstructor
public class CheckerOutcomes {

  private final RoleDefinition role;
  private final StepRelay relay;
  private final StandingClaims reports;
  private final StopDoors doors;
  private final StateService state;

  private boolean stands(String taskId, String sha) {
    return state
        .task(taskId)
        .map(taskState -> taskState.work().deployment())
        .filter(deployment -> deployment.live() && deployment.tips().equals(sha))
        .isPresent();
  }

  /**
   * A task closed while acceptance read is gone, and its verdict is refused at the door; any other
   * is a deploy moved on.
   */
  private AcceptanceEnding notStanding(String taskId) {
    return state.task(taskId).isEmpty() ? AcceptanceEnding.GONE : AcceptanceEnding.DROPPED;
  }

  /**
   * What acceptance made of the session's decline: no dispute ends the check, a first one goes to
   * whoever stands in for the human, and one after that to the human alone, since only a right the
   * human grants is never answered by another.
   */
  public AcceptanceEnding declined(
      String taskId, AcceptanceDecline decline, boolean disputedBefore) {
    if (!stands(taskId, decline.sha())) {
      return notStanding(taskId);
    }
    if (!decline.failure().isBlank()) {
      doors.stops().stop(taskId, TaskStop.Trigger.ACCEPTANCE_FAILED, decline.failure());
      return AcceptanceEnding.FAILED;
    }
    if (decline.dispute().isBlank()) {
      return AcceptanceEnding.DECLINED;
    }
    String said =
        "Acceptance disputes your answer to its round, on "
            + decline.sha()
            + ":\n"
            + decline.dispute();
    reports.ask(taskId, disputedBefore ? AgentReport.PERMISSION : AgentReport.QUESTION, said);
    log.atInfo()
        .setMessage("acceptance disputes")
        .addKeyValue("task", taskId)
        .addKeyValue("again", disputedBefore)
        .log();
    return disputedBefore ? AcceptanceEnding.ESCALATED : AcceptanceEnding.DISPUTED;
  }

  /** A verdict on a sha no longer the deploy's tip is dropped, whatever it found. */
  public AcceptanceEnding apply(String taskId, TaskState task, AcceptanceVerdict verdict) {
    AcceptanceEnding ending =
        stands(taskId, verdict.sha()) ? verdict.ending() : notStanding(taskId);
    switch (ending) {
      case PASSED ->
          state.reduce(
              taskId,
              (reducer, current) ->
                  reducer.deploys().checkerPassed(current, role.id(), verdict.sha()));
      case NOT_MET -> notMet(taskId, task, verdict);
      case UNPROVABLE -> unprovable(taskId, verdict);
      case FAILED -> failed(taskId, verdict);
      default ->
          log.atInfo()
              .setMessage("acceptance verdict kept")
              .addKeyValue("task", taskId)
              .addKeyValue("ending", ending)
              .log();
    }
    return ending;
  }

  private boolean notMet(String taskId, TaskState task, AcceptanceVerdict verdict) {
    String facts =
        verdict.sha()
            + ":\n"
            + verdict.notMet().stream()
                .map(AcceptanceVerdict.Row::line)
                .collect(Collectors.joining("\n"));
    StepRelay.Claim claim =
        new StepRelay.Claim(
            SessionStanding.of(task),
            opensTheTurn ->
                reports.reportWhileStanding(
                    taskId,
                    task,
                    ReportLandings.relayed(),
                    AgentReport.PLAIN,
                    "acceptance: not met; relayed",
                    opensTheTurn),
            opened -> reports.undoClaim(taskId, task, opened));
    boolean sent = relayed(taskId, facts, claim);
    if (sent) {
      String digest =
          Objects.requireNonNull(Objects.requireNonNull(task.work().deployment()).askedDigest());
      state.reduce(
          taskId,
          (reducer, current) ->
              reducer.deploys().checkerRoundSent(current, role.id(), digest, facts));
    }
    log.atInfo()
        .setMessage("acceptance returns the round")
        .addKeyValue("task", taskId)
        .addKeyValue("rows", verdict.notMet().size())
        .addKeyValue("sent", sent)
        .log();
    return sent;
  }

  private boolean relayed(String taskId, String facts, StepRelay.Claim claim) {
    try {
      return OriginContext.asChecker(
          role.id(),
          () -> relay.relay(taskId, Step.ACCEPTANCE_ROUND, facts, StepRelay.Delivery.ROUND, claim));
    } catch (TaskMovedOn _) {
      log.atDebug().setMessage("round dropped").addKeyValue("task", taskId).log();
      return false;
    }
  }

  private void unprovable(String taskId, AcceptanceVerdict verdict) {
    String said =
        verdict.question().isBlank()
            ? verdict.rows().stream()
                .filter(row -> row.status() != AcceptanceVerdict.Status.MET)
                .map(AcceptanceVerdict.Row::line)
                .collect(Collectors.joining("\n"))
            : verdict.question();
    reports.ask(
        taskId,
        AgentReport.QUESTION,
        AcceptanceQuestion.PREFIX
            + verdict.sha()
            + ":\n"
            + (said.isBlank() ? "the check named no criterion" : said));
    log.atInfo()
        .setMessage("acceptance asks")
        .addKeyValue("task", taskId)
        .addKeyValue("rows", verdict.rows().size())
        .log();
  }

  /** The round cannot start without {@code input}: the stop ends on a read that finds it. */
  public void unread(String taskId, String input) {
    doors
        .stops()
        .stop(taskId, TaskStop.Trigger.ACCEPTANCE_UNREAD, "no " + input + " to check against");
    log.atWarn()
        .setMessage("acceptance input unread")
        .addKeyValue("task", taskId)
        .addKeyValue("input", input)
        .log();
  }

  public void inputsRead(String taskId) {
    doors.endings().endOnInputRead(taskId);
  }

  private void failed(String taskId, AcceptanceVerdict verdict) {
    doors.stops().stop(taskId, TaskStop.Trigger.ACCEPTANCE_FAILED, verdict.failure());
    log.atWarn()
        .setMessage("acceptance check failed")
        .addKeyValue("task", taskId)
        .addKeyValue("cause", verdict.failure())
        .log();
  }
}
