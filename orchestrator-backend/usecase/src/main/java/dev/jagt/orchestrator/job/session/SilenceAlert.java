package dev.jagt.orchestrator.job.session;

import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.util.Locale;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Logs a stopped task once per silence and forgets it when the silence ends. */
@Service
@RequiredArgsConstructor
@Slf4j
class SilenceAlert {

  private final StateService stateService;

  void alert(String taskId, TaskState task, long now) {
    if (!WatchdogService.watches(task.standing().status()) || !SessionPhase.silent(task)) {
      forgetAlert(taskId, task);
      return;
    }
    long since = SessionPhase.silentSince(task);
    if (SessionPhase.silentSinceUnasked(task) == 0
        || task.round().toldOrNone().said(ToldOnce.Kind.SILENCE, String.valueOf(since))) {
      return;
    }
    String said = Objects.requireNonNullElse(SessionPhase.silentBecause(task), "no sign of life");
    stateService.reduce(
        taskId,
        (reducer, current) ->
            reducer.gates().told(current, ToldOnce.Kind.SILENCE, String.valueOf(since)));
    log.atWarn()
        .setMessage("task stopped")
        .addKeyValue("task", taskId)
        .addKeyValue("said", OneLine.clipped(said))
        .addKeyValue("cause", cause(task.work().session()))
        .addKeyValue("silent", (now - since) / 60_000)
        .log();
  }

  private void forgetAlert(String taskId, TaskState task) {
    if (task.round().toldOrNone().has(ToldOnce.Kind.SILENCE)) {
      stateService.reduce(
          taskId, (reducer, current) -> reducer.gates().untold(current, ToldOnce.Kind.SILENCE));
    }
  }

  private static String cause(Session session) {
    Session.Halt halt = session.halt();
    if (halt == null) {
      return "silent";
    }
    return halt.cause() != null ? halt.cause() : halt.kind().name().toLowerCase(Locale.ROOT);
  }
}
