package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.source.CurrentOrigin;
import dev.jagt.orchestrator.flow.source.MergedRefresh;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.port.GitDistrust;
import dev.jagt.orchestrator.port.codehost.RequestlessShip;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * What a task's facts read from outside its stored state: its agent's window, its ship, and what a
 * press alone reads: the repository's trust, the merges, the findings awaiting an answer and who
 * pressed; {@code configured} is the reach the configuration gives the task.
 */
public record FactSources(
    AgentPresence agents,
    RequestlessShip requestless,
    GitDistrust trust,
    MergedRefresh merged,
    CurrentOrigin origin,
    Function<String, Optional<String>> findings,
    ConfiguredReach configured) {

  boolean agentLive(String taskId) {
    if (agents.agentLive(taskId) instanceof Reading.Read<Boolean>(Boolean live)) {
      return live;
    }
    throw Refusal.byState("Cannot tell whether the session runs, its window was not read");
  }

  boolean shippedNoRequest(TaskState task) {
    return requestless.stands(task);
  }

  /** Read once, on the first ask: a press that does not reach the gate reads nothing. */
  Supplier<Optional<String>> distrust(String taskId) {
    return once(() -> distrusted(taskId));
  }

  private Optional<String> distrusted(String taskId) {
    Reading<String> read = trust.distrusted(taskId);
    if (read instanceof Reading.Read<String>(String reason)) {
      return Optional.of(reason);
    }
    if (read instanceof Reading.Gone<String>) {
      return Optional.empty();
    }
    throw Refusal.byState("git state of " + taskId + " could not be read: " + read.words());
  }

  Supplier<Optional<String>> findingsOpen(String taskId) {
    return once(() -> findings.apply(taskId));
  }

  BooleanSupplier mergedNow(String taskId) {
    Supplier<Boolean> read = once(() -> merged.refresh(taskId));
    return read::get;
  }

  @Nullable ActionOrigin pressedBy() {
    return origin.current();
  }

  private static <T> Supplier<T> once(Supplier<T> read) {
    AtomicReference<@Nullable T> held = new AtomicReference<>();
    return () -> {
      T value = held.get();
      if (value == null) {
        value = read.get();
        held.set(value);
      }
      return value;
    };
  }
}
