package dev.jagt.orchestrator.surface.board.task;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.surface.board.task.TaskCommandsController.ActionResult;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class TypedLineController {

  private final SessionTyping typing;
  private final CommandService commands;
  private final TaskRefs refs;

  /** A line typed where a round is read: it goes into the session, never over the brief on disk. */
  @PostMapping("/tasks/say")
  public ActionResult say(@RequestParam("task") String taskId, @RequestBody LineRequest request) {
    String line = request.line() == null ? "" : request.line().strip();
    if (line.isBlank()) {
      throw new IllegalArgumentException("There is nothing to say");
    }
    return new ActionResult(typing.say(taskId, line), refs.of(taskId));
  }

  /** The line travels in the body, never the URL, and goes through the verb's own gate. */
  @PostMapping("/tasks/run")
  public ActionResult run(@RequestParam("task") String taskId, @RequestBody LineRequest request) {
    String line = request.line() == null ? "" : request.line().strip();
    if (line.isBlank()) {
      throw new IllegalArgumentException("There is nothing to run");
    }
    return new ActionResult(commands.executeLine(taskId, TaskAction.RUN, line), refs.of(taskId));
  }

  @PostMapping("/tasks/key")
  public ActionResult key(@RequestParam("task") String taskId, @RequestBody KeyRequest request) {
    WindowInput.Key key;
    try {
      key = WindowInput.Key.valueOf(String.valueOf(request.key()));
    } catch (IllegalArgumentException _) {
      throw new IllegalArgumentException("Not a key a session accepts: " + request.key());
    }
    return new ActionResult(typing.press(taskId, key), refs.of(taskId));
  }

  public record LineRequest(String line) {}

  public record KeyRequest(String key) {}
}
