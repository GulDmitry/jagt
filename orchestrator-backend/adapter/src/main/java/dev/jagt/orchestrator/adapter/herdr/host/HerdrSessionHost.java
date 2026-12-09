package dev.jagt.orchestrator.adapter.herdr.host;

import dev.jagt.orchestrator.adapter.herdr.HerdrReads;
import dev.jagt.orchestrator.adapter.terminal.SessionEnvironment;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import java.util.Optional;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * Windows are tabs of one workspace, labelled with the window's name. A tab has no command of its
 * own, so the line is typed into its shell, which it replaces.
 */
@Service
@ConditionalOnProperty(name = "orchestrator.multiplexer", havingValue = "herdr")
@Slf4j
public class HerdrSessionHost extends HerdrWindowHost {

  private final HerdrWindows windows;
  private final HerdrReads reads;
  private final HerdrPanes panes;

  public HerdrSessionHost(
      HerdrWindows windows,
      HerdrReads reads,
      HerdrPanes panes,
      SessionEnvironment environment,
      AgentLaunch agentRuntime) {
    super(windows, reads, environment, agentRuntime);
    this.windows = windows;
    this.reads = reads;
    this.panes = panes;
  }

  @Override
  public WindowState taskWindowState(String session, String taskId) {
    synchronized (lock()) {
      return find(session, taskId)
          .flatMap(window -> panes.running(session, window))
          .map(running -> running ? WindowState.AGENT_RUNNING : WindowState.DEAD_SHELL)
          .orElse(WindowState.MISSING);
    }
  }

  @Override
  public Optional<String> exitTail(String session, String taskId) {
    synchronized (lock()) {
      return find(session, taskId).flatMap(window -> panes.exitTail(session, window));
    }
  }

  @Override
  public Optional<String> screenOf(String session, String taskId) {
    synchronized (lock()) {
      return find(session, taskId).flatMap(window -> panes.screen(session, window));
    }
  }

  @Override
  public boolean nudgeTaskWindow(String session, String taskId, String message) {
    return toPane(session, taskId, window -> panes.nudge(session, window, message));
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
    synchronized (lock()) {
      Optional<HerdrReads.Window> window = find(session, taskId);
      return window.isPresent() && panes.deliver(window.get(), send);
    }
  }

  /** Closing a tab also ends its processes, the agent with them. */
  @Override
  public int killTaskWindows(String session, String taskId) {
    synchronized (lock()) {
      int killed = 0;
      for (HerdrReads.Window window : reads.windows(session)) {
        if (window.name().equals(taskId) && windows.close(session, window.tabId())) {
          killed++;
          reads.forget(session, taskId, window.paneId());
          log.atInfo()
              .setMessage("task window closed")
              .addKeyValue("task", taskId)
              .addKeyValue("window", window.tabId())
              .log();
        }
      }
      reads.changed();
      return killed;
    }
  }

  @Override
  public long lastWindowActivityMillis(String session, String taskId) {
    synchronized (lock()) {
      Optional<HerdrReads.Window> window = find(session, taskId);
      if (window.isEmpty()) {
        reads.forget(session, taskId, "");
        return 0L;
      }
      return reads.activityMillis(session, window.get());
    }
  }
}
