package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.terminal.TaskWindows;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** What a task's window shows of the task: its status and whose move it is. */
@Service
@RequiredArgsConstructor
public class WindowStates {

  private final ConfigService configService;
  private final TaskWindows taskWindows;

  public void report(String taskId, String status, String move) {
    ConfigFile config = configService.load();
    String session =
        TaskSessions.in(
            taskWindows.sessionName(config.viewer().session()),
            config.viewer().sharedView(),
            taskId);
    taskWindows.reportTaskState(session, taskId, status, move);
  }
}
