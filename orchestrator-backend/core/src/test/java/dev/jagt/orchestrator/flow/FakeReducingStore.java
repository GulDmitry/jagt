package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;

final class FakeReducingStore implements ReducingStore {

  private final TaskReducer reducer;
  private TaskState held;

  FakeReducingStore(TaskChart chart, TaskState held) {
    this.reducer = new TaskReducer(chart, _ -> {}, _ -> {}, _ -> {}, _ -> {});
    this.held = held;
  }

  TaskState held() {
    return held;
  }

  void hold(TaskState task) {
    held = task;
  }

  @Override
  public Optional<TaskState> task(String taskId) {
    return Optional.of(held);
  }

  @Override
  public String canonicalTaskId(String idOrAlias) {
    return idOrAlias;
  }

  @Override
  public boolean updateTask(String taskId, UnaryOperator<TaskState> update) {
    held = update.apply(held);
    return true;
  }

  @Override
  public boolean reduce(String taskId, BiFunction<TaskReducer, TaskState, TaskState> update) {
    held = update.apply(reducer, held);
    return true;
  }
}
