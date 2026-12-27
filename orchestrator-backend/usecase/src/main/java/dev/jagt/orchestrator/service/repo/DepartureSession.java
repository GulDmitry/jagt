package dev.jagt.orchestrator.service.repo;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.task.observe.Reading;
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

  AgentRun agentRun(String taskId) {
    Reading<WindowScreen.WindowState> state = screens.windowState(taskId);
    if (state instanceof Reading.Read<WindowScreen.WindowState>(var held)) {
      return held == WindowScreen.WindowState.AGENT_RUNNING
          ? new AgentRun.Running()
          : new AgentRun.Absent();
    }
    return state instanceof Reading.Gone<WindowScreen.WindowState>
        ? new AgentRun.Absent()
        : new AgentRun.Unread(state.words());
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

  /** Exactly one of three: an agent runs in the window, none does, or the window was not read. */
  sealed interface AgentRun {

    record Running() implements AgentRun {}

    record Absent() implements AgentRun {}

    record Unread(String cause) implements AgentRun {}
  }
}
