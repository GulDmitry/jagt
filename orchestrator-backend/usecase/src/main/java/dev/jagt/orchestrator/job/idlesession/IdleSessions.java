package dev.jagt.orchestrator.job.idlesession;

import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.service.SessionActivity;
import dev.jagt.orchestrator.task.TaskState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Which live sessions stopped working: nothing is owed to or by them, and their cache is gone. */
@Service
@RequiredArgsConstructor
public class IdleSessions {

  private final SessionActivity activity;

  public boolean endable(String taskId, TaskState task) {
    return SessionPhase.of(task.work().session()).live()
        && nothingOwed(task)
        && activity.cold(taskId)
        && !activity.composing(taskId);
  }

  private static boolean nothingOwed(TaskState task) {
    return SessionPhase.idlesByDesign(task) && !task.standing().report().asks();
  }
}
