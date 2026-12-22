package dev.jagt.orchestrator.surface.board.task;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.jagt.orchestrator.flow.Pressed;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.TaskLauncher;
import dev.jagt.orchestrator.task.launch.LaunchRequest;
import dev.jagt.orchestrator.task.launch.Launched;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Slf4j
public class TaskCommandsController {

  private final CommandService commands;
  private final TaskLauncher launcher;
  private final TaskRefs refs;

  /**
   * No aliases: a renamed verb is accepted only where a human types, and a page offering the old id
   * is stale.
   */
  @PostMapping("/tasks/actions/{actionId}")
  public PressResult act(
      @RequestParam("task") String taskId,
      @PathVariable String actionId,
      @RequestParam(value = "project", required = false) @Nullable String project) {
    TaskAction action =
        TaskAction.byId(actionId)
            .orElseThrow(() -> new IllegalArgumentException("Unknown action '" + actionId + "'"));
    Pressed pressed = commands.press(taskId, action, project);
    return new PressResult(
        pressed.message(), pressed.kind() == Outcome.Kind.NOTHING, refs.of(taskId));
  }

  /** Slow on purpose when a ticket is named: reading it is a remote call. */
  @PostMapping("/tasks")
  public ActionResult launch(@RequestBody LaunchRequest request) {
    LaunchRequest normalized = request.normalized();
    Launched launched = launched(normalized);
    String started = launched.taskId();
    if (started == null) {
      log.atWarn()
          .setMessage("launch refused")
          .addKeyValue("ref", normalized.ref())
          .addKeyValue("project", normalized.project())
          .addKeyValue("said", OneLine.clipped(launched.message()))
          .addKeyValue("cause", launched.reason().name().toLowerCase(Locale.ROOT))
          .log();
      throw new Refusal(
          launched.reason() == Launched.Reason.BRANCH_EXISTS
              ? Refusal.Code.BRANCH_EXISTS
              : Refusal.Code.STATE,
          launched.message());
    }
    return new ActionResult(launched.message(), refs.of(started));
  }

  private Launched launched(LaunchRequest request) {
    try {
      return request.project() == null
          ? launcher.launchUnplaced(request)
          : launcher.launch(request);
    } catch (IllegalArgumentException e) {
      log.atWarn()
          .setMessage("launch refused")
          .addKeyValue("ref", request.ref())
          .addKeyValue("project", request.project())
          .addKeyValue("said", OneLine.clipped(String.valueOf(e.getMessage())))
          .addKeyValue("cause", Causes.of(e))
          .log();
      throw e;
    }
  }

  /**
   * {@code about}: the task the verb acted on, flattened into the answer; none for a global one.
   */
  public record ActionResult(String message, @JsonUnwrapped TaskRefs.Ref about) {

    public static ActionResult global(String message) {
      return new ActionResult(message, TaskRefs.Ref.none());
    }
  }

  /** {@code quiet}: the press changed nothing, so its button says so until the card moves. */
  public record PressResult(String message, boolean quiet, @JsonUnwrapped TaskRefs.Ref about) {}
}
