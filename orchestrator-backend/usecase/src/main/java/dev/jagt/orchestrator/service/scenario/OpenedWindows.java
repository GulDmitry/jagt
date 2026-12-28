package dev.jagt.orchestrator.service.scenario;

import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.presence.WindowFound;
import dev.jagt.orchestrator.service.session.SessionWindow;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.text.AnsiEscapes;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** The windows jagt opens that are no task's: the login and each project's acceptance session. */
@Service
@RequiredArgsConstructor
public class OpenedWindows {

  public static final String LOGIN = "login";

  private final TaskWindows host;
  private final WindowScreen screens;
  private final WindowInput input;
  private final ConfigService configService;

  /** The names of those that are open now. */
  public List<String> open() {
    String session = session();
    return candidates().stream()
        .filter(name -> WindowFound.of(screens.taskWindowState(session, name)).isPresent())
        .toList();
  }

  public SessionWindow windowOf(String name) {
    return new SessionWindow(session(), known(name));
  }

  public Reading<String> screen(String name) {
    return screens
        .screenOf(session(), known(name))
        .then(shown -> new Reading.Read<>(AnsiEscapes.strip(shown).stripTrailing()));
  }

  public String say(String name, String line) {
    if (!input.nudgeTaskWindow(session(), known(name), line)) {
      throw new IllegalStateException(
          "No window " + name + " is open — open it, then say it again.");
    }
    return "Said to " + name + ".";
  }

  private String session() {
    return host.sessionName(configService.load().viewer().session());
  }

  private String known(String name) {
    if (!candidates().contains(name)) {
      throw new IllegalArgumentException("Not a window jagt opens: " + name);
    }
    return name;
  }

  private List<String> candidates() {
    List<String> names = new ArrayList<>(List.of(LOGIN));
    configService
        .load()
        .projects()
        .keySet()
        .forEach(project -> names.add(ScenarioWindows.PREFIX + project));
    return names;
  }
}
