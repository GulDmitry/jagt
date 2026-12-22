package dev.jagt.orchestrator.service.report;

import dev.jagt.orchestrator.config.role.CaseBook;
import dev.jagt.orchestrator.config.role.brief.SessionCases;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.journal.MissLog;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * A session's reply closes its turn only where a case of that step takes it; a miss is recorded and
 * its reason handed back.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ReplyDoor {

  private final SessionCases cases;
  private final StateService stateService;
  private final MissLog misses;

  /**
   * A plain reply restating the status the open step moved the task to, which no case of the step
   * takes: a progress note, which neither closes the turn nor stops the task.
   */
  public boolean notes(String taskId, TaskStatus reported, AgentReport kind) {
    String id = stateService.canonicalTaskId(taskId);
    Optional<TaskState> task = stateService.task(id);
    Turn turn = task.map(taskState -> taskState.work().turnOrNone()).orElse(Turn.none());
    boolean restates =
        kind == AgentReport.PLAIN
            && task.map(taskState -> taskState.standing().status() == reported).orElse(false);
    return restates
        && sentForAnotherStatus(turn, reported)
        && cases.book().replies(turn.step()).map(r -> !r.takes(reported, kind)).orElse(false);
  }

  private static boolean sentForAnotherStatus(Turn turn, TaskStatus reported) {
    String sentAt = turn.sentAt();
    return turn.open() && sentAt != null && !sentAt.equals(reported.name());
  }

  /**
   * Why no case takes the reply, empty when it is taken: a reply with no turn open, or to a step no
   * case names, is taken.
   */
  public Optional<String> refusal(String taskId, TaskStatus reported, AgentReport kind) {
    String id = stateService.canonicalTaskId(taskId);
    Optional<TaskState> task = stateService.task(id);
    Turn turn = task.map(taskState -> taskState.work().turnOrNone()).orElse(Turn.none());
    Optional<CaseBook.Replies> expected =
        turn.open() ? cases.book().replies(turn.step()) : Optional.empty();
    if (expected.isEmpty() || expected.get().takes(reported, kind)) {
      return Optional.empty();
    }
    String got = reported + "; " + CaseBook.Replies.kind(kind);
    misses.refused(
        id, turn.step(), task.orElseThrow().standing().status(), got, expected.get().toString());
    log.atWarn()
        .setMessage("reply refused")
        .addKeyValue("task", id)
        .addKeyValue("step", turn.step())
        .addKeyValue("got", got)
        .addKeyValue("expected", expected.get().toString())
        .addKeyValue("cause", "no case of the step takes it")
        .addKeyValue("effect", "the report not applied, the task stopped")
        .addKeyValue("fix", SessionCases.FILE)
        .log();
    return Optional.of("no case of " + turn.step() + " takes " + got + ", only " + expected.get());
  }
}
