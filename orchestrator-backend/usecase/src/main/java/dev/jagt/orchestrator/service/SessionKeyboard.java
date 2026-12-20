package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.service.session.SessionRoles;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** The keys and lines a human's hands put into a task's running session. */
@Service
@RequiredArgsConstructor
public class SessionKeyboard {

  private final WindowInput windowInput;
  private final AgentRuntime runtime;
  private final SessionRoles roles;
  private final AgentWindows windows;
  private final DraftReads drafts;

  String shellEscape() {
    return roles
        .running()
        .launch()
        .shellEscape()
        .orElseThrow(
            () -> Refusal.byState(runtime.displayName() + " has no shell escape to run a line"));
  }

  void typed(String id, String text) {
    String session = windows.session(id);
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

  void pressed(String id, WindowInput.Key key) {
    String session = windows.session(id);
    if (!windows.running(session, id) || !windowInput.pressTaskWindow(session, id, key)) {
      throw new IllegalStateException(
          "No "
              + runtime.displayName()
              + " session is running for "
              + id
              + " — restart the agent, then press the key again.");
    }
  }

  boolean interrupted(String id) {
    String session = windows.session(id);
    if (!windows.running(session, id)
        || !drafts
            .shown(session, id)
            .filter(shown -> drafts.screenOf(id).working(shown))
            .isPresent()) {
      return false;
    }
    return windowInput.pressTaskWindow(session, id, WindowInput.Key.ESCAPE);
  }
}
