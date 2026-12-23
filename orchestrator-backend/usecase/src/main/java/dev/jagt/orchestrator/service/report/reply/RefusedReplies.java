package dev.jagt.orchestrator.service.report.reply;

import dev.jagt.orchestrator.config.role.CaseBook;
import dev.jagt.orchestrator.config.role.brief.SessionCases;
import dev.jagt.orchestrator.protocol.Reported;
import dev.jagt.orchestrator.service.journal.MissLog;
import dev.jagt.orchestrator.service.stop.StopDoors;
import dev.jagt.orchestrator.service.turn.TurnDoors;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * A reply outside what the open step takes is refused in the turn and written to the miss log; the
 * third in one turn owes the task a stop for the human.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RefusedReplies {

  static final String MARK = "refusals";
  static final int STOPS_AT = 3;

  private final MissLog misses;
  private final TurnDoors turns;
  private final StopDoors doors;

  public void refused(
      String taskId, TaskStatus at, Reported reply, Map<TaskStatus, Set<AgentReport>> allowed) {
    Turn turn = turns.turns().of(taskId);
    String got = reply.status() + "; " + CaseBook.Replies.kind(reply.claimed());
    String expected = expected(allowed);
    misses.refused(taskId, turn.step(), at, got, expected);
    int refusals = refusalsIn(turn) + 1;
    log.atWarn()
        .setMessage("reply refused")
        .addKeyValue("task", taskId)
        .addKeyValue("step", turn.step())
        .addKeyValue("got", got)
        .addKeyValue("expected", expected)
        .addKeyValue("repeats", refusals)
        .addKeyValue("cause", "no case of the step takes it")
        .addKeyValue("effect", "the report not applied")
        .addKeyValue("fix", SessionCases.FILE)
        .log();
    if (refusals < STOPS_AT) {
      turns.marks().mark(taskId, MARK, turn.id() + ":" + refusals);
      return;
    }
    turns.marks().unmark(taskId, MARK);
    doors
        .owed()
        .owe(
            taskId,
            TaskStop.Trigger.MISS,
            "no case of " + turn.step() + " takes " + got + ", only " + expected);
  }

  private static int refusalsIn(Turn turn) {
    String mark = turn.mark(MARK);
    String prefix = turn.id() + ":";
    return mark != null && mark.startsWith(prefix)
        ? Integer.parseInt(mark.substring(prefix.length()))
        : 0;
  }

  private static String expected(Map<TaskStatus, Set<AgentReport>> allowed) {
    return new TreeMap<>(allowed)
        .entrySet().stream()
            .map(entry ->
                entry.getKey()
                    + "; "
                    + entry.getValue().stream()
                        .map(CaseBook.Replies::kind)
                        .sorted()
                        .collect(Collectors.joining(", ")))
            .collect(Collectors.joining(" | "));
  }
}
