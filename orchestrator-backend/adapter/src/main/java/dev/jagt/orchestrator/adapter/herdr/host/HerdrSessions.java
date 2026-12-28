package dev.jagt.orchestrator.adapter.herdr.host;

import dev.jagt.orchestrator.adapter.herdr.HerdrReads;
import dev.jagt.orchestrator.adapter.herdr.events.HerdrServerUp;
import dev.jagt.orchestrator.adapter.terminal.SessionEnvironment;
import java.nio.file.Path;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/** Shared lock, window lookup, creation, replacement and session setup for herdr roles. */
@Service
@ConditionalOnProperty(name = "orchestrator.multiplexer", havingValue = "herdr")
@RequiredArgsConstructor
@Slf4j
public final class HerdrSessions {

  private final Object lock = new Object();
  private final HerdrWindows windows;
  private final HerdrReads reads;
  private final SessionEnvironment environment;
  private final ApplicationEventPublisher events;

  Object lock() {
    return lock;
  }

  HerdrWindows windows() {
    return windows;
  }

  HerdrReads reads() {
    return reads;
  }

  SessionEnvironment environment() {
    return environment;
  }

  Optional<HerdrReads.Window> find(String session, String taskId) {
    return reads.windows(session).stream()
        .filter(window -> window.name().equals(taskId))
        .findFirst();
  }

  HerdrReads.Window openReplaced(
      String session, String dedicatedTitle, String name, Path cwd, String line) {
    return replace(session, name, cwd, environment.prefix(cwd) + line);
  }

  HerdrReads.Window openShown(
      String session, String dedicatedTitle, String name, Path cwd, String line) {
    HerdrReads.Window window = replace(session, name, cwd, line);
    windows.ensureViewer(session, dedicatedTitle, environment.viewerDir());
    return window;
  }

  private HerdrReads.Window replace(String session, String name, Path cwd, String line) {
    String ensured = windows.ensureWorkspace(session, environment.root());
    events.publishEvent(new HerdrServerUp(session));
    boolean wasInFront = find(session, name).filter(HerdrReads.Window::focused).isPresent();
    closeWindows(session, name);
    HerdrReads.Window window = windows.open(session, ensured, name, cwd, line);
    if (wasInFront) {
      windows.focus(session, window);
    }
    return window;
  }

  int closeWindows(String session, String taskId) {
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
