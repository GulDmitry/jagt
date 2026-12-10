package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.service.session.SessionLines;
import dev.jagt.orchestrator.task.TaskState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** What is typed or pressed into a task's running session, as the human would in its window. */
@Service
@RequiredArgsConstructor
@Slf4j
public class SessionTyping implements SessionLines {

  private final StateService stateService;
  private final WindowInput windowInput;
  private final AgentRuntime runtime;
  private final AgentRoles roles;
  private final AgentWindows windows;
  private final DraftReads drafts;
  private final SessionRelay relay;

  private TaskState requireTask(String taskId) {
    return stateService.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskId));
  }

  /**
   * A line the human types, typed into the running session as they would have typed it in its
   * window. Never a relay: that OVERWRITES task_context.md, and the round's brief is still what the
   * agent is working from.
   */
  @Override
  public String say(String taskId, String line) {
    String id = stateService.canonicalTaskId(taskId);
    TaskState task = requireTask(id);
    String session = windows.session(id);
    if (windows.cold(task) && !drafts.promptOpen(session, id)) {
      return relay.under(id, line, FreshReason.COLD_PROMPT);
    }
    typed(session, id, line);
    log.atInfo()
        .setMessage("line said to agent")
        .addKeyValue("task", id)
        .addKeyValue("alias", task.ticket().alias())
        .addKeyValue("said", OneLine.clipped(line))
        .log();
    return "Said to the agent.";
  }

  /** A cold session is typed into too: a shell line never reaches the model. */
  public String run(String taskId, String line) {
    String id = stateService.canonicalTaskId(taskId);
    TaskState task = requireTask(id);
    String escape =
        roles
            .launch()
            .shellEscape()
            .orElseThrow(() ->
                Refusal.byState(runtime.displayName() + " has no shell escape to run a line"));
    typed(windows.session(id), id, escape + line);
    log.atInfo()
        .setMessage("line run in agent")
        .addKeyValue("task", id)
        .addKeyValue("alias", task.ticket().alias())
        .addKeyValue("chars", line.length())
        .log();
    return "Run in the agent's window.";
  }

  private void typed(String session, String id, String text) {
    if (!windows.running(session, id) || !windowInput.nudgeTaskWindow(session, id, text)) {
      throw new IllegalStateException(
          "No "
              + runtime.displayName()
              + " session is running for "
              + id
              + " — restart the agent, then say it again.");
    }
    drafts
        .undelivered(session, id, text)
        .ifPresent(cause -> {
          throw new IllegalStateException(
              "The line was typed into " + id + "'s window, but " + cause + ".");
        });
  }

  public String press(String taskId, WindowInput.Key key) {
    String id = stateService.canonicalTaskId(taskId);
    requireTask(id);
    String session = windows.session(id);
    if (!windows.running(session, id) || !windowInput.pressTaskWindow(session, id, key)) {
      throw new IllegalStateException(
          "No "
              + runtime.displayName()
              + " session is running for "
              + id
              + " — restart the agent, then press the key again.");
    }
    return "Pressed " + key + ".";
  }

  /** Presses the runtime's interrupt where its turn is running; false where nothing ran. */
  public boolean interrupt(String taskId) {
    String id = stateService.canonicalTaskId(taskId);
    String session = windows.session(id);
    if (!windows.running(session, id)
        || !drafts.shown(session, id).filter(roles.screen()::working).isPresent()) {
      return false;
    }
    return windowInput.pressTaskWindow(session, id, WindowInput.Key.ESCAPE);
  }
}
