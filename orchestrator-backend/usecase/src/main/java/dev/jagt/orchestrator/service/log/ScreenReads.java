package dev.jagt.orchestrator.service.log;

import dev.jagt.orchestrator.protocol.debug.ScreenRead;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.text.ListTail;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** What a task's terminal shows now; nothing here sends a key. */
@Service
@RequiredArgsConstructor
public class ScreenReads {

  static final int MAX_CHARS = 100_000;

  private final SessionScreens sessions;

  public String screen(ScreenRead request) {
    Reading<String> screen = sessions.screen(request.taskId());
    if (screen instanceof Reading.Read<String>(String shown)) {
      return ReadBounds.newest(lastLines(shown, request.count()), MAX_CHARS);
    }
    return screen instanceof Reading.Gone<String>
        ? request.taskId() + " has no screen"
        : request.taskId() + " screen could not be read: " + screen.words();
  }

  private static String lastLines(String shown, int count) {
    List<String> lines = shown.lines().toList();
    return String.join("\n", ListTail.last(lines, count));
  }
}
