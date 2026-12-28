package dev.jagt.orchestrator.job.master;

import dev.jagt.orchestrator.flow.Pressed;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * A verb pressed as the human's own press would be, unless the task touched a path its project
 * keeps for them.
 */
@Component
@RequiredArgsConstructor
@Slf4j
class MasterPress {

  private final CommandService commands;
  private final HumanPaths humanPaths;
  private final TaskStops stops;
  private final TurnMarks marks;

  /** False where the press was left to the human or refused. */
  boolean press(String taskId, TaskState task, TaskAction action) {
    Optional<String> touched = humanPaths.touched(task);
    String left = task.work().arbiterOrNone().left();
    if (touched.isPresent()) {
      // A step left waiting is offered again every tick.
      String step = action.id() + " " + touched.get();
      if (!step.equals(left)) {
        marks.left(taskId, step);
        log.atInfo()
            .setMessage("master leaves it")
            .addKeyValue("task", taskId)
            .addKeyValue("cmd", action.id())
            .addKeyValue("path", touched.get())
            .log();
      }
      return false;
    }
    if (!left.isEmpty()) {
      marks.took(taskId);
    }
    return execute(taskId, action);
  }

  /** A verb no path of the task can keep from the human; false where the move was refused. */
  boolean execute(String taskId, TaskAction action) {
    return stops.moveDue(taskId) && pressed(taskId, action);
  }

  /**
   * A lift the door lets the Master press: a stopped task is the one place no move is due, so none
   * is counted.
   */
  boolean lift(String taskId) {
    return pressed(taskId, TaskAction.LIFT);
  }

  private boolean pressed(String taskId, TaskAction action) {
    log.atInfo()
        .setMessage("master presses")
        .addKeyValue("task", taskId)
        .addKeyValue("cmd", action.id())
        .log();
    // Through the same door a human's press uses, so an illegal move is refused rather than taken,
    // and
    // stamped as the Master's so what a verb does on its behalf can differ from what it does on
    // yours.
    try {
      Pressed pressed =
          OriginContext.as(ActionOrigin.MASTER, () -> commands.press(taskId, action, null));
      if (pressed.kind() == Outcome.Kind.NOTHING) {
        log.atInfo()
            .setMessage("master press refused")
            .addKeyValue("task", taskId)
            .addKeyValue("cmd", action.id())
            .addKeyValue("cause", pressed.message())
            .log();
        return false;
      }
    } catch (Refusal refused) {
      log.atInfo()
          .setMessage("master press refused")
          .addKeyValue("task", taskId)
          .addKeyValue("cmd", action.id())
          .addKeyValue("cause", Causes.of(refused))
          .log();
      return false;
    } catch (IllegalArgumentException | IllegalStateException refused) {
      log.atWarn()
          .setMessage("master press refused")
          .addKeyValue("task", taskId)
          .addKeyValue("cmd", action.id())
          .addKeyValue("cause", Causes.of(refused))
          .log();
      return false;
    }
    return true;
  }
}
