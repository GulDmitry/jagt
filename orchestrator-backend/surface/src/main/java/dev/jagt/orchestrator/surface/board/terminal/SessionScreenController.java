package dev.jagt.orchestrator.surface.board.terminal;

import dev.jagt.orchestrator.service.SessionScreens;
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
    return screens
        .screen(taskId)
        .map(shown -> new Screen(true, shown))
        .orElseGet(() -> new Screen(false, ""));
  }

  public record Screen(boolean held, String shown) {}
}
