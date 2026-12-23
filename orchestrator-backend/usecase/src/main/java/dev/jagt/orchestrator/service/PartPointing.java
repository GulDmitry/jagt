package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.plan.PartRun;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Tells each part's live window which file holds its brief: a launch reads the worktree's own
 * task_context.md, which two parts of one repository share.
 */
@Service
@RequiredArgsConstructor
public class PartPointing {

  private final StateService state;
  private final AgentWindows windows;
  private final WindowInput input;
  private final Set<String> pointed = ConcurrentHashMap.newKeySet();

  /** Types the line into each live window of an unended part not yet told. */
  public synchronized void point(String taskId) {
    String session = windows.session(taskId);
    state
        .task(taskId)
        .ifPresent(task ->
            task.gate().parts().stream()
                .filter(part -> !part.ended() && !pointed.contains(part.windowKey(taskId)))
                .filter(part -> windows.running(session, part.windowKey(taskId)))
                .forEach(part -> pointAt(session, taskId, part)));
  }

  /** A window opened over: its new session is told again. */
  synchronized void forget(String windowKey) {
    pointed.remove(windowKey);
  }

  private void pointAt(String session, String taskId, PartRun part) {
    String key = part.windowKey(taskId);
    String line =
        "Read "
            + Artifact.partContextFileName(part.id())
            + " now: it is the brief of your part "
            + part.id()
            + ".";
    if (input.nudgeTaskWindow(session, key, line)) {
      pointed.add(key);
    }
  }
}
