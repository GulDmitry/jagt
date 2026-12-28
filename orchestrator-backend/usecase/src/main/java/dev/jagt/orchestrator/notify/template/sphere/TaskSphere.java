package dev.jagt.orchestrator.notify.template.sphere;

import dev.jagt.orchestrator.flow.Move;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.StopDef;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.StopReason;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** The placeholders about the task and the point told for it. */
final class TaskSphere {

  private static final String UNOWNED_WHO = "nobody: roles." + Arbiter.ID + ".mine";

  private TaskSphere() {}

  static void declare(Declarations declarations, NextMove next, ConfigService config) {
    declarations.add("task", Sphere.TASK, subject -> Optional.of(orEmpty(subject.sent().taskId())));
    declarations.add("alias", Sphere.TASK, subject -> Optional.of(orEmpty(subject.sent().alias())));
    declarations.fact("ticket", Sphere.TASK, task -> task.ticket().ticketUrl());
    declarations.fact(
        "status", Sphere.TASK, task -> task.standing().status().name().toLowerCase(Locale.ROOT));
    declarations.fact("said", Sphere.TASK, TaskSphere::lastLine);
    declarations.fact("next", Sphere.TASK, task -> nextOf(next, task));
    declarations.fact("project", Sphere.TASK, TaskState::project);
    declarations.add(
        "role",
        Sphere.TASK,
        subject -> Optional.of(subject.task().map(task -> roleOf(task, subject)).orElse("")));
    declarations.fact("stop", Sphere.TASK, TaskSphere::stopOf);
    declarations.fact("who", Sphere.TASK, task -> whoEnds(config, task));
    declarations.fact("origin", Sphere.TASK, TaskSphere::originOf);
  }

  private static String orEmpty(@Nullable String text) {
    return text == null ? "" : text;
  }

  private static @Nullable String nextOf(NextMove next, TaskState task) {
    Move move = next.of(task);
    return move.ask() == null ? move.hint() : move.ask();
  }

  private static String whoEnds(ConfigService config, TaskState task) {
    TaskStop stop = task.work().stop();
    if (stop == null) {
      return "";
    }
    Map<String, StopDef> defs = config.load().notifications().stopDefs();
    return StopReason.of(stop.trigger())
        .map(reason -> defs.get(reason.id()))
        .map(StopDef::role)
        .orElse(stop.trigger() == TaskStop.Trigger.UNOWNED ? UNOWNED_WHO : "");
  }

  private static String lastLine(TaskState task) {
    String message = task.standing().message();
    if (message == null) {
      return "";
    }
    return Arrays.stream(message.split("\n"))
        .filter(line -> !line.isBlank())
        .reduce((_, last) -> last)
        .orElse("");
  }

  private static @Nullable String stopOf(TaskState task) {
    return task.work().stop() == null ? null : task.work().stop().trigger().reason();
  }

  private static String roleOf(TaskState task, PointSubject subject) {
    return task.work().roles().keySet().stream()
        .filter(role -> subject.sent().point().startsWith(role + "-"))
        .findFirst()
        .orElse("");
  }

  private static @Nullable String originOf(TaskState task) {
    return task.standing().history().stream()
        .reduce((_, b) -> b)
        .map(StatusChange::origin)
        .map(ActionOrigin::label)
        .orElse(null);
  }
}
