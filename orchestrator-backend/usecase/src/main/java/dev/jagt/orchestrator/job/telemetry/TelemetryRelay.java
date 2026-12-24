package dev.jagt.orchestrator.job.telemetry;

import dev.jagt.orchestrator.port.StateEvents.StateWritten;
import dev.jagt.orchestrator.port.telemetry.Telemetry;
import dev.jagt.orchestrator.port.telemetry.TelemetryEvent;
import dev.jagt.orchestrator.port.telemetry.TelemetryField;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.time.Clock;
import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Builds one event per task state change and one per check run and hands it to the telemetry seam.
 * The facts are typed and none is free text; the allow-list of {@code
 * orchestrator.telemetry.fields} is applied once, where the event is built.
 */
@Component
@RequiredArgsConstructor
public class TelemetryRelay {

  private final Telemetry telemetry;
  private final TelemetryProperties properties;
  private final Clock clock;

  @EventListener
  void stateWritten(StateWritten written) {
    written
        .tasks()
        .forEach((taskId, task) -> {
          TaskState before = written.previous().get(taskId);
          if (before == null || before.standing().status() != task.standing().status()) {
            send(TelemetryEvent.STATE_CHANGED, taskFacts(taskId, task));
          }
        });
  }

  /** A check the task's own gate ran and passed, with how long it took. */
  public void checkPassed(String taskId, TaskState task, String check, Duration took) {
    checkRan(taskId, task, check, "pass", took);
  }

  /** A check the task's own gate ran and failed, with how long it took. */
  public void checkFailed(String taskId, TaskState task, String check, Duration took) {
    checkRan(taskId, task, check, "fail", took);
  }

  private void checkRan(String taskId, TaskState task, String check, String result, Duration took) {
    Map<TelemetryField, Object> facts = taskFacts(taskId, task);
    facts.put(TelemetryField.CHECK, check);
    facts.put(TelemetryField.RESULT, result);
    facts.put(TelemetryField.DURATION_MS, took.toMillis());
    send(TelemetryEvent.CHECK_RAN, facts);
  }

  private static Map<TelemetryField, Object> taskFacts(String taskId, TaskState task) {
    Map<TelemetryField, Object> facts = new EnumMap<>(TelemetryField.class);
    facts.put(TelemetryField.TASK_ID, taskId);
    putIfPresent(facts, TelemetryField.TICKET_KEY, task.ticket().alias());
    putIfPresent(facts, TelemetryField.PROJECT, task.project());
    facts.put(TelemetryField.STATE, task.standing().status().name());
    TokenUsage usage = task.gate().totalUsage();
    facts.put(TelemetryField.TOKENS, usage.total());
    facts.put(TelemetryField.COST, usage.costUsd());
    return facts;
  }

  private static void putIfPresent(
      Map<TelemetryField, Object> facts, TelemetryField field, @Nullable Object value) {
    if (value != null) {
      facts.put(field, value);
    }
  }

  private void send(String name, Map<TelemetryField, Object> facts) {
    telemetry.send(TelemetryEvent.of(name, clock.millis(), properties.allowed(), facts));
  }
}
