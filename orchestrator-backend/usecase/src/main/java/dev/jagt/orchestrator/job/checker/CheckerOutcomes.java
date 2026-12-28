package dev.jagt.orchestrator.job.checker;

import dev.jagt.orchestrator.config.role.RoleDefinition;
import dev.jagt.orchestrator.flow.ReportLandings;
import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.flow.StepPolicy.StopRow;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.OneLine;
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
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Step;
import java.util.Objects;
import java.util.Optional;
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

  /**
   * Where {@code sha} is no longer the deploy's tip: a task closed while acceptance read is gone,
   * and its verdict is refused at the door; any other is a deploy moved on.
   */
  private Optional<AcceptanceEnding> notStanding(String taskId, String sha) {
    boolean stands =
        state
            .task(taskId)
            .map(taskState -> taskState.work().deployment())
            .filter(deployment -> deployment.live() && deployment.tips().equals(sha))
            .isPresent();
    if (stands) {
      return Optional.empty();
    }
    return Optional.of(
        state.task(taskId).isEmpty() ? AcceptanceEnding.GONE : AcceptanceEnding.DROPPED);
  }

  /**
   * What acceptance made of the session's decline: no dispute ends the check, a first one goes to
   * whoever stands in for the human, and one after that to the human alone where {@code
   * acceptKept}, else again to whoever stands in.
   */
  public AcceptanceEnding declined(
      String taskId, AcceptanceDecline decline, boolean disputedBefore, boolean acceptKept) {
    AcceptanceEnding ending =
        notStanding(taskId, decline.sha())
            .orElseGet(() -> settled(taskId, decline, disputedBefore, acceptKept));
    AcceptanceEnded.of(taskId, decline, ending).log();
    return ending;
  }

  private AcceptanceEnding settled(
      String taskId, AcceptanceDecline decline, boolean disputedBefore, boolean acceptKept) {
    if (!decline.failure().isBlank()) {
      failed(taskId, decline.failure());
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
    reports.ask(
        taskId, disputedBefore && acceptKept ? AgentReport.PERMISSION : AgentReport.QUESTION, said);
    return disputedBefore ? AcceptanceEnding.ESCALATED : AcceptanceEnding.DISPUTED;
  }

  /** A verdict on a sha no longer the deploy's tip is dropped, whatever it found. */
  public AcceptanceEnding apply(String taskId, TaskState task, AcceptanceVerdict verdict) {
    AcceptanceEnding ending = notStanding(taskId, verdict.sha()).orElseGet(verdict::ending);
    switch (ending) {
      case PASSED ->
          state.reduce(
              taskId,
              (reducer, current) ->
                  reducer.deploys().checkerPassed(current, role.id(), verdict.sha()));
      case NOT_MET -> notMet(taskId, task, verdict);
      case UNPROVABLE ->
          reports.ask(
              taskId,
              AgentReport.QUESTION,
              AcceptanceQuestion.PREFIX + verdict.sha() + ":\n" + verdict.asked());
      case FAILED -> failed(taskId, verdict.failure());
      case OVER_BUDGET -> overBudget(taskId, verdict.failure());
      default -> {}
    }
    AcceptanceEnded.of(taskId, verdict, ending).log();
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

  /** The round cannot start without {@code input}: the stop ends on a read that finds it. */
  public void unread(String taskId, String input) {
    doors.owed().owe(taskId, StopRow.ACCEPTANCE_UNREAD.due("no " + input + " to check against"));
    log.atWarn()
        .setMessage("acceptance input unread")
        .addKeyValue("task", taskId)
        .addKeyValue("input", input)
        .log();
  }

  public void inputsRead(String taskId) {
    doors.endings().endOnInputRead(taskId);
  }

  private void failed(String taskId, String failure) {
    doors.owed().owe(taskId, StopRow.ACCEPTANCE_FAILED.due(failure));
    log.atWarn()
        .setMessage("acceptance check failed")
        .addKeyValue("task", taskId)
        .addKeyValue("cause", OneLine.clipped(failure))
        .log();
  }

  private void overBudget(String taskId, String reached) {
    doors
        .owed()
        .owe(
            taskId,
            StopRow.BUDGET.due(
                "acceptance check: "
                    + reached
                    + "; the limit is orchestrator.assistant.maxCostUsd in jagt.yml"));
    log.atWarn()
        .setMessage("acceptance over budget")
        .addKeyValue("task", taskId)
        .addKeyValue("cause", OneLine.clipped(reached))
        .addKeyValue("fix", "orchestrator.assistant.maxCostUsd")
        .log();
  }
}
