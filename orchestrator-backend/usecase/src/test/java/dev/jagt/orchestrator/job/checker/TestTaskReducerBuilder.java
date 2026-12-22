package dev.jagt.orchestrator.job.checker;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;

public record TestTaskReducerBuilder() {

  public static TestTaskReducerBuilder taskReducer() {
    return new TestTaskReducerBuilder();
  }

  public TaskReducer build() {
    return new TaskReducer(
        new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});
  }
}
