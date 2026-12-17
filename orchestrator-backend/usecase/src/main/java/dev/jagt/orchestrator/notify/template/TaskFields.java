package dev.jagt.orchestrator.notify.template;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

public final class TaskFields {

  private TaskFields() {}

  public static Map<String, Supplier<String>> of(
      Optional<TaskState> task, String point, Function<TaskState, @Nullable String> nextOf) {
    return Map.ofEntries(
        value("ticket", () -> ofTask(task, taskState -> taskState.ticket().ticketUrl())),
        value(
            "status",
            () -> ofTask(task, state -> state.standing().status().name().toLowerCase(Locale.ROOT))),
        value("said", () -> ofTask(task, TaskFields::lastLine)),
        value("next", () -> ofTask(task, nextOf)),
        value("project", () -> ofTask(task, TaskState::project)),
        value(
            "requests",
            () -> ofTask(task, state -> String.join("\n", state.placement().requests()))),
        value(
            "request",
            () ->
                ofTask(
                    task, state -> state.placement().requests().stream().findFirst().orElse(""))),
        value("pipeline", () -> ofTask(task, TaskFields::pipelineOf)),
        value("sha", () -> ofTask(task, TaskFields::tip)),
        value("role", () -> ofTask(task, state -> roleOf(state, point))),
        value("stop", () -> ofTask(task, TaskFields::stopOf)),
        value("origin", () -> ofTask(task, TaskFields::originOf)));
  }

  private static Map.Entry<String, Supplier<String>> value(String key, Supplier<String> read) {
    return Map.entry(key, read);
  }

  private static String ofTask(
      Optional<TaskState> task, Function<TaskState, @Nullable String> read) {
    return task.map(read).orElse("");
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

  private static @Nullable String pipelineOf(TaskState task) {
    return task.checks().pipelineUrl() == null
        ? task.checks().pipelineStatus()
        : task.checks().pipelineUrl();
  }

  private static @Nullable String tip(TaskState task) {
    return task.checks().checksTip() == null ? task.checks().headTip() : task.checks().checksTip();
  }

  private static String roleOf(TaskState task, String point) {
    return task.work().roles().keySet().stream()
        .filter(role -> point.startsWith(role + "-"))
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
