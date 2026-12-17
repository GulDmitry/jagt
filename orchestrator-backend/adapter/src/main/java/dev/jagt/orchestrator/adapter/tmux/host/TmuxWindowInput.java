package dev.jagt.orchestrator.adapter.tmux.host;

import dev.jagt.orchestrator.port.terminal.WindowInput;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(
    name = "orchestrator.multiplexer",
    havingValue = "tmux",
    matchIfMissing = true)
@RequiredArgsConstructor
public class TmuxWindowInput implements WindowInput {

  private static final String DIGIT_PREFIX = "DIGIT_";

  private static final Map<Key, String> KEY_NAMES =
      Map.of(
          Key.ESCAPE, "Escape",
          Key.UP, "Up",
          Key.DOWN, "Down",
          Key.LEFT, "Left",
          Key.RIGHT, "Right",
          Key.TAB, "Tab",
          Key.SPACE, "Space",
          Key.ENTER, "Enter",
          Key.CTRL_C, "C-c",
          Key.CTRL_U, "C-u");

  private final TmuxSessions sessions;

  @Override
  public boolean nudgeTaskWindow(String session, String taskId, String message) {
    synchronized (sessions.lock()) {
      var windowId = sessions.find(session, taskId);
      if (windowId.isEmpty()) {
        return false;
      }
      sessions
          .processes()
          .run(
              null,
              TmuxSessions.TIMEOUT,
              sessions.tmux("send-keys", "-t", windowId.get(), "-l", message))
          .expectSuccess("tmux send-keys (nudge) " + taskId);
      enter(windowId.get(), taskId);
      return true;
    }
  }

  @Override
  public boolean submitTaskWindow(String session, String taskId) {
    synchronized (sessions.lock()) {
      var windowId = sessions.find(session, taskId);
      windowId.ifPresent(id -> enter(id, taskId));
      return windowId.isPresent();
    }
  }

  @Override
  public boolean pressTaskWindow(String session, String taskId, Key key) {
    synchronized (sessions.lock()) {
      var windowId = sessions.find(session, taskId);
      if (windowId.isEmpty()) {
        return false;
      }
      sessions
          .processes()
          .run(
              null,
              TmuxSessions.TIMEOUT,
              sessions.tmux("send-keys", "-t", windowId.get(), keyName(key)))
          .expectSuccess("tmux send-keys " + key + " " + taskId);
      sessions.reads().changed();
      return true;
    }
  }

  static String keyName(Key key) {
    String name = key.name();
    if (name.startsWith(DIGIT_PREFIX)) {
      return name.substring(DIGIT_PREFIX.length());
    }
    return Objects.requireNonNull(KEY_NAMES.get(key));
  }

  private void enter(String windowId, String taskId) {
    sessions
        .processes()
        .run(null, TmuxSessions.TIMEOUT, sessions.tmux("send-keys", "-t", windowId, "Enter"))
        .expectSuccess("tmux send-keys Enter " + taskId);
    sessions.reads().changed();
  }
}
