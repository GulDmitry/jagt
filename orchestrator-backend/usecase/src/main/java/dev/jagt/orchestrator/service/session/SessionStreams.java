package dev.jagt.orchestrator.service.session;

import dev.jagt.orchestrator.port.terminal.WindowStream;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.scenario.OpenedWindows;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** The windows a human may watch and type into live: a task's session, and those jagt opens. */
@Service
@RequiredArgsConstructor
public class SessionStreams {

  private final WindowStream stream;
  private final SessionScreens sessions;
  private final OpenedWindows opened;

  public Optional<WindowStream.WindowView> ofTask(
      String taskId, int columns, int rows, WindowStream.OutputSink sink) {
    return open(sessions.windowOf(taskId), columns, rows, sink);
  }

  public Optional<WindowStream.WindowView> ofWindow(
      String name, int columns, int rows, WindowStream.OutputSink sink) {
    return open(opened.windowOf(name), columns, rows, sink);
  }

  private Optional<WindowStream.WindowView> open(
      SessionWindow window, int columns, int rows, WindowStream.OutputSink sink) {
    return stream.open(window.session(), window.name(), columns, rows, sink);
  }
}
