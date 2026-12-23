package dev.jagt.orchestrator.service.report.reply;

import dev.jagt.orchestrator.config.role.CaseBook;
import dev.jagt.orchestrator.config.role.brief.SessionCases;
import dev.jagt.orchestrator.flow.ReportLandings;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * The replies the open turn's step takes, by reported status: what its cases take that a session
 * may report, and a progress note.
 */
@Component
@RequiredArgsConstructor
public class AllowedReplies {

  private final SessionCases cases;
  private final StateService stateService;

  /** Empty where no turn is open or no case names its step: any reply is taken. */
  public Map<TaskStatus, Set<AgentReport>> of(String taskId) {
    Optional<TaskState> task = stateService.task(stateService.canonicalTaskId(taskId));
    Turn turn = turnOf(task);
    Optional<CaseBook.Replies> replies =
        turn.open() ? cases.book().replies(turn.step()) : Optional.empty();
    if (replies.isEmpty()) {
      return Map.of();
    }
    Map<TaskStatus, Set<AgentReport>> allowed = new EnumMap<>(TaskStatus.class);
    replies.get().statuses().stream()
        .filter(ReportLandings::reportable)
        .forEach(status -> allowed.put(status, replies.get().kinds()));
    task.map(taskState -> taskState.standing().status())
        .filter(status -> sentForAnotherStatus(turn, status))
        .ifPresent(status -> allowed.put(status, withPlain(allowed.get(status))));
    return allowed;
  }

  /**
   * A plain reply restating the status the open step moved the task to, which no case of the step
   * takes: a progress note, which neither closes the turn nor stops the task.
   */
  public boolean notes(String taskId, TaskStatus reported, AgentReport kind) {
    Optional<TaskState> task = stateService.task(stateService.canonicalTaskId(taskId));
    Turn turn = turnOf(task);
    boolean restates =
        kind == AgentReport.PLAIN
            && task.map(taskState -> taskState.standing().status() == reported).orElse(false);
    return restates
        && sentForAnotherStatus(turn, reported)
        && cases.book().replies(turn.step()).map(r -> !r.takes(reported, kind)).orElse(false);
  }

  private static Turn turnOf(Optional<TaskState> task) {
    return task.map(taskState -> taskState.work().turnOrNone()).orElse(Turn.none());
  }

  private static boolean sentForAnotherStatus(Turn turn, TaskStatus status) {
    String sentAt = turn.sentAt();
    return turn.open() && sentAt != null && !sentAt.equals(status.name());
  }

  private static Set<AgentReport> withPlain(@Nullable Set<AgentReport> kinds) {
    Set<AgentReport> grown = EnumSet.of(AgentReport.PLAIN);
    if (kinds != null) {
      grown.addAll(kinds);
    }
    return grown;
  }
}
