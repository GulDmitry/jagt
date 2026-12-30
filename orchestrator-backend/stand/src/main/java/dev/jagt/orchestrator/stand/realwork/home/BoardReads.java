package dev.jagt.orchestrator.stand.realwork.home;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import tools.jackson.databind.JsonNode;

/**
 * What the board's own {@code state.json} says of each task: its status, its steps, its plan gate
 * and its stop.
 */
record BoardReads(JsonNode state) {

  Map<String, String> statuses() {
    Map<String, String> statuses = new TreeMap<>();
    for (Map.Entry<String, JsonNode> task : state.path("tasks").properties()) {
      statuses.put(task.getKey(), task.getValue().path("status").asString());
    }
    return statuses;
  }

  List<String> lines() {
    List<String> lines = new ArrayList<>();
    for (Map.Entry<String, String> task : statuses().entrySet()) {
      String id = task.getKey();
      JsonNode body = state.path("tasks").path(id);
      lines.add("task " + id + ": " + task.getValue());
      lines.add("task " + id + " steps: " + steps(body.path("history")));
      if (body.path("planGate").isString()) {
        lines.add("task " + id + " plan gate: " + body.path("planGate").asString());
      }
      if (body.path("stop").isObject()) {
        lines.add("task " + id + " stop: " + body.path("stop").path("trigger").asString());
      }
    }
    if (lines.isEmpty()) {
      lines.add("no task on the board");
    }
    return lines;
  }

  private static String steps(JsonNode history) {
    List<String> steps = new ArrayList<>();
    for (JsonNode step : history) {
      steps.add(step.path("status").asString() + " by " + step.path("origin").asString());
    }
    return steps.isEmpty() ? "none" : String.join(", ", steps);
  }
}
