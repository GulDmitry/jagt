package dev.jagt.orchestrator.service.repo;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** The session of a task a repository leaves: whether an agent runs in it, and telling it. */
@Component
@RequiredArgsConstructor
@Slf4j
public class DepartureSession {

  private final SessionScreens screens;
  private final SessionRelay relay;

  boolean agentRuns(String taskId) {
    try {
      return screens.windowState(taskId) == WindowScreen.WindowState.AGENT_RUNNING;
    } catch (WindowsUnreadable _) {
      return true;
    }
  }

  void tell(String taskId, TaskRepo repo, String cause) {
    try {
      relay.relayUnder(
          taskId,
          "jagt took "
              + repo.project()
              + " out of this task: "
              + cause
              + ". Its branch "
              + taskId
              + " is kept; do not work there.");
    } catch (PortFailure unheard) {
      log.atWarn()
          .setMessage("session not told of repository leaving")
          .addKeyValue("task", taskId)
          .addKeyValue("project", repo.project())
          .addKeyValue("cause", unheard.toString())
          .addKeyValue(
              "effect",
              "the repository is out of the task; the session learns it from its next brief")
          .log();
    }
  }
}
