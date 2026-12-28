package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.session.SessionLines;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** What is typed or pressed into a task's running session, as the human would in its window. */
@Service
@RequiredArgsConstructor
@Slf4j
public class SessionTyping implements SessionLines {

  private final StateService stateService;
  private final SessionActivity activity;
  private final SessionKeyboard keyboard;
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
    Optional<FreshReason> fresh = activity.freshReasonWithoutPrompt(id, task);
    if (fresh.isPresent()) {
      return relay.under(id, line, fresh.get());
    }
    keyboard.typed(id, line);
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
    keyboard.typed(id, keyboard.shellEscape() + line);
    log.atInfo()
        .setMessage("line run in agent")
        .addKeyValue("task", id)
        .addKeyValue("alias", task.ticket().alias())
        .addKeyValue("chars", line.length())
        .log();
    return "Run in the agent's window.";
  }

  public String press(String taskId, WindowInput.Key key) {
    String id = stateService.canonicalTaskId(taskId);
    requireTask(id);
    keyboard.pressed(id, key);
    return "Pressed " + key + ".";
  }

  /** Presses the runtime's interrupt where its turn is running; false where nothing ran. */
  public boolean interrupt(String taskId) {
    return keyboard.interrupted(stateService.canonicalTaskId(taskId));
  }
}
