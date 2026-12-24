package dev.jagt.orchestrator.adapter.herdr.host;

import dev.jagt.orchestrator.adapter.herdr.HerdrReads;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import java.util.Optional;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "orchestrator.multiplexer", havingValue = "herdr")
@RequiredArgsConstructor
public class HerdrWindowInput implements WindowInput {

  private final HerdrSessions sessions;
  private final HerdrPanes panes;
  private final HerdrNudges nudges;

  @Override
  public boolean nudgeTaskWindow(String session, String taskId, String message) {
    synchronized (sessions.lock()) {
      return sessions
          .find(session, taskId)
          .map(window -> nudges.nudge(session, window, message))
          .orElse(false);
    }
  }

  @Override
  public boolean submitTaskWindow(String session, String taskId) {
    return pressTaskWindow(session, taskId, Key.ENTER);
  }

  @Override
  public boolean pressTaskWindow(String session, String taskId, Key key) {
    return toPane(session, taskId, window -> panes.press(session, window, key));
  }

  private boolean toPane(String session, String taskId, Consumer<HerdrReads.Window> send) {
    synchronized (sessions.lock()) {
      Optional<HerdrReads.Window> window = sessions.find(session, taskId);
      return window.isPresent() && panes.deliver(window.get(), send);
    }
  }
}
