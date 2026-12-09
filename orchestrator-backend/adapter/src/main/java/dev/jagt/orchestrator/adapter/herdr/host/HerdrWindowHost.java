package dev.jagt.orchestrator.adapter.herdr.host;

import dev.jagt.orchestrator.adapter.herdr.HerdrReads;
import dev.jagt.orchestrator.adapter.terminal.AbstractSessionHost;
import dev.jagt.orchestrator.adapter.terminal.SessionEnvironment;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import java.nio.file.Path;
import java.util.Optional;

/** The hooks that open, find, show and label a herdr window: a tab of the session's workspace. */
abstract class HerdrWindowHost extends AbstractSessionHost<String, HerdrReads.Window> {

  private final HerdrWindows windows;
  private final HerdrReads reads;

  HerdrWindowHost(
      HerdrWindows windows,
      HerdrReads reads,
      SessionEnvironment environment,
      AgentLaunch agentRuntime) {
    super(agentRuntime, environment);
    this.windows = windows;
    this.reads = reads;
  }

  @Override
  protected HerdrReads.Window newWindow(
      String session, String workspace, String name, Path cwd, String command) {
    return windows.open(session, workspace, name, cwd, command);
  }

  @Override
  protected boolean inFront(String session, String name) {
    return find(session, name).filter(HerdrReads.Window::focused).isPresent();
  }

  @Override
  protected void select(String session, HerdrReads.Window window) {
    windows.focus(session, window);
  }

  @Override
  protected void label(String session, HerdrReads.Window window, String alias) {
    windows.label(session, window, alias);
  }

  @Override
  protected String windowId(HerdrReads.Window window) {
    return window.tabId();
  }

  @Override
  protected Optional<HerdrReads.Window> find(String session, String taskId) {
    return reads.windows(session).stream()
        .filter(window -> window.name().equals(taskId))
        .findFirst();
  }

  @Override
  protected String ensureSession(String session) {
    return windows.ensureWorkspace(session, environment().root());
  }

  @Override
  protected void ensureViewer(String session, String dedicatedTitle) {
    windows.ensureViewer(session, dedicatedTitle, environment().viewerDir());
  }
}
