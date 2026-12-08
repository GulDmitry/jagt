package dev.jagt.orchestrator.service.report;

import dev.jagt.orchestrator.flow.StatusSets;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

@Slf4j
final class ReportLog {

  private ReportLog() {}

  static void replacedStop(String taskId, Optional<TaskState> before, Optional<TaskState> now) {
    TaskStop standing = before.map(taskState -> taskState.work().stop()).orElse(null);
    if (standing != null && now.filter(taskState -> taskState.work().stopped()).isEmpty()) {
      log.atInfo()
          .setMessage("stop lifted")
          .addKeyValue("task", taskId)
          .addKeyValue("trigger", standing.trigger())
          .addKeyValue("cause", "new request")
          .addKeyValue("request", standing.request())
          .log();
    }
  }

  static void change(
      String taskId,
      @Nullable String alias,
      TaskStatus previous,
      TaskStatus landed,
      @Nullable String shortMessage,
      AgentReport means,
      boolean askedNow) {
    if (landed == previous) {
      if (askedNow) {
        log.atInfo()
            .setMessage("agent asked")
            .addKeyValue("task", taskId)
            .addKeyValue("alias", alias)
            .addKeyValue("status", landed)
            .addKeyValue("said", shortMessage)
            .log();
      } else if (StatusSets.holdsItsLine(landed) && !means.asks()) {
        log.atInfo()
            .setMessage("agent line held off the card")
            .addKeyValue("task", taskId)
            .addKeyValue("alias", alias)
            .addKeyValue("status", landed)
            .addKeyValue("said", shortMessage == null ? "" : shortMessage)
            .log();
      }
    } else {
      log.atInfo()
          .setMessage("agent status changed")
          .addKeyValue("task", taskId)
          .addKeyValue("alias", alias)
          .addKeyValue("status", landed)
          .addKeyValue("previous", previous)
          .addKeyValue("said", shortMessage == null ? "" : shortMessage)
          .log();
    }
  }
}
