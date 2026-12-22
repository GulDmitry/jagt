package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.flow.VerificationBeat;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
class VerifyRounds {

  private final StateService stateService;
  private final StepRelay relay;
  private final AgentStatusReports statusReports;
  private final Clock clock;

  void started(String taskId) {
    stateService.reduce(taskId, (_, current) -> VerificationBeat.started(current, clock.millis()));
  }

  /**
   * A tree whose failure was already relayed, its re-run's red read: the stop waits for the
   * reconcile pass, so no third run precedes it.
   */
  boolean stopPending(TaskState read, Optional<String> key) {
    return repeatsTree(read, key) && VerificationBeat.failedAgain(read);
  }

  private void failedAgain(String taskId, String facts) {
    stateService.reduce(
        taskId,
        (reducer, current) ->
            VerificationBeat.repeated(
                reducer.gates().told(current, ToldOnce.Kind.VERIFY_OUTPUT, cut(facts))));
  }

  private static boolean repeatsTree(TaskState read, Optional<String> key) {
    return key.filter(tree -> read.round().toldOrNone().said(ToldOnce.Kind.VERIFY_FAILED, tree))
        .isPresent();
  }

  private static String cut(String facts) {
    return facts.substring(0, Math.min(facts.length(), TaskStops.MAX_EVIDENCE + 1));
  }

  void unverified(String taskId, List<String> names) {
    stateService.updateTask(
        taskId,
        current ->
            current.withChecks(checks ->
                checks.withUnverified(
                    Stream.concat(checks.unverified().stream(), names.stream())
                        .distinct()
                        .toList())));
  }

  boolean stillThisRound(String taskId, TaskState taken, Step step) {
    Optional<TaskState> now = stateService.task(taskId);
    boolean same =
        now.filter(task ->
                task.standing().status() == taken.standing().status()
                    && task.standing().statusSince() == taken.standing().statusSince())
            .isPresent();
    if (!same) {
      log.atInfo()
          .setMessage("verification outdated")
          .addKeyValue("task", taskId)
          .addKeyValue("step", step.id())
          .addKeyValue("status", now.map(task -> task.standing().status().name()).orElse("gone"))
          .log();
    }
    return same;
  }

  /**
   * A round stopped at its ceiling stays at VERIFYING, verified anew once the human lifts the stop.
   */
  void returned(
      String taskId, TaskState read, Optional<String> key, Step step, String facts, String said) {
    if (repeatsTree(read, key)) {
      failedAgain(taskId, facts);
      return;
    }
    boolean told;
    try {
      told = relay.relay(taskId, step, facts, StepRelay.Delivery.ROUND, SessionStanding.of(read));
    } catch (TaskMovedOn _) {
      return;
    }
    if (told) {
      key.ifPresent(failing ->
          stateService.reduce(
              taskId,
              (reducer, current) ->
                  reducer
                      .gates()
                      .told(
                          reducer.gates().told(current, ToldOnce.Kind.VERIFY_FAILED, failing),
                          ToldOnce.Kind.VERIFY_OUTPUT,
                          cut(facts))));
    } else if (stateService
        .task(taskId)
        .filter(taskState -> taskState.work().stopped())
        .isPresent()) {
      return;
    }
    statusReports.verified(false, said, taskId);
  }
}
