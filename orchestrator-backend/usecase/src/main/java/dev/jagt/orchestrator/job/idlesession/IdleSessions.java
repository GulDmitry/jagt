package dev.jagt.orchestrator.job.idlesession;

import dev.jagt.orchestrator.flow.session.Liveness;
import dev.jagt.orchestrator.flow.session.Silence;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionActivity;
import dev.jagt.orchestrator.task.TaskState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Which live sessions stopped working: nothing is owed to or by them, and their cache is gone. */
@Service
@RequiredArgsConstructor
public class IdleSessions {

  private final SessionActivity activity;
  private final ConfigService configService;

  public boolean endable(String taskId, TaskState task) {
    return Liveness.live(task.work().session())
        && nothingOwed(task)
        && idleEnough(taskId, task)
        && !activity.composing(taskId);
  }

  private boolean idleEnough(String taskId, TaskState task) {
    return configService.load().agent().endIdleAtTurnEndOrDefault()
        ? !Liveness.working(task.work().session())
        : activity.cold(taskId);
  }

  private static boolean nothingOwed(TaskState task) {
    return Silence.idlesByDesign(task) && !task.standing().report().asks();
  }
}
