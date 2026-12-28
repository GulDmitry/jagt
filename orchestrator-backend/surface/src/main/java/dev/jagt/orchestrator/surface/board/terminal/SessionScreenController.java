package dev.jagt.orchestrator.surface.board.terminal;

import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.task.observe.Reading;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SessionScreenController {

  private final SessionScreens screens;

  /**
   * The open task's session as it reads now; `held` is false when no window holds it, whatever
   * `shown` is.
   */
  @GetMapping("/tasks/screen")
  public Screen screen(@RequestParam("task") String taskId) {
    return Screen.of(screens.screen(taskId));
  }

  public record Screen(boolean held, String shown) {

    /** A screen that cannot be read is refused, never shown as an empty one. */
    static Screen of(Reading<String> reading) {
      if (reading instanceof Reading.Read<String>(String shown)) {
        return new Screen(true, shown);
      }
      if (reading instanceof Reading.Gone<String>) {
        return new Screen(false, "");
      }
      throw new IllegalStateException("The screen could not be read: " + reading.words());
    }
  }
}
