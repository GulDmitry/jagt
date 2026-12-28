package dev.jagt.orchestrator.service.scenario;

import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.assistant.CheckerReader;
import dev.jagt.orchestrator.port.terminal.CommandWindows;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.presence.WindowFound;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * One window of an agent per project in a workspace: running, it is focused; else opened. Each
 * window's ending is read from the window, as a task's is, and logged once.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ScenarioWindows {

  static final String PREFIX = "acceptance-";

  private final TaskWindows sessions;
  private final WindowScreen screens;
  private final CommandWindows commands;
  private final ConfigService config;
  private final AgentLaunch agent;
  private final Map<String, Boolean> seenRunning = new ConcurrentHashMap<>();

  public String open(
      String project, String model, String prompt, CheckerReader.Workspace workspace) {
    String session = sessions.sessionName(config.load().viewer().session());
    String name = PREFIX + project;
    if (WindowFound.of(screens.taskWindowState(session, name))
            .filter(WindowScreen.WindowState.AGENT_RUNNING::equals)
            .isPresent()
        && sessions.focusTaskWindow(session, session, name)) {
      log.atInfo().setMessage("acceptance session focused").addKeyValue("project", project).log();
      return "the acceptance session of " + project + " already runs: focused";
    }
    Path root = workspace.root();
    commands.openShellWindow(
        session, session, name, root, agent.workspaceCommand(root, model, prompt, workspace));
    seenRunning.put(project, false);
    log.atInfo().setMessage("acceptance session opened").addKeyValue("project", project).log();
    return "acceptance session of " + project + " opened in " + root;
  }

  /** Logs the ending of every opened window that has ended, once, and stops watching it. */
  public void watch() {
    String session = sessions.sessionName(config.load().viewer().session());
    seenRunning.forEach((project, running) -> look(session, project, running));
  }

  private void look(String session, String project, boolean running) {
    String name = PREFIX + project;
    Optional<WindowScreen.WindowState> state;
    try {
      state = WindowFound.of(screens.taskWindowState(session, name));
    } catch (WindowsUnreadable _) {
      return;
    }
    if (state.filter(WindowScreen.WindowState.AGENT_RUNNING::equals).isPresent()) {
      seenRunning.put(project, true);
    } else if (running || state.isPresent()) {
      seenRunning.remove(project);
      ended(session, name, project, ending(state, running));
    }
  }

  private static String ending(Optional<WindowScreen.WindowState> state, boolean ranBefore) {
    if (state.isEmpty()) {
      return "gone";
    }
    return ranBefore ? "finished" : "failed";
  }

  private void ended(String session, String name, String project, String ending) {
    var line =
        ("failed".equals(ending) ? log.atWarn() : log.atInfo())
            .setMessage("acceptance session ended")
            .addKeyValue("project", project)
            .addKeyValue("ending", ending);
    String printed = tail(session, name).orElse(null);
    if (printed != null) {
      line = line.addKeyValue("cause", printed);
    }
    line.log();
  }

  private Optional<String> tail(String session, String name) {
    return screens.exitTail(session, name) instanceof Reading.Read<String>(String printed)
        ? Optional.ofNullable(OneLine.clipped(printed)).filter(t -> !t.isBlank())
        : Optional.empty();
  }
}
