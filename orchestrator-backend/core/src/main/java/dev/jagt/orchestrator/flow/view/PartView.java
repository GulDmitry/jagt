package dev.jagt.orchestrator.flow.view;

import com.fasterxml.jackson.annotation.JsonValue;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.PartRun;
import java.util.List;

/** One part of a task on its one card, served as the line its hover shows. */
public record PartView(String id, String repo, PartRun.State state) {

  static List<PartView> of(TaskState task) {
    List<PartRun> parts = task.gate().parts();
    return parts.stream()
        .map(part -> new PartView(part.id(), part.repo(), part.stateIn(parts)))
        .toList();
  }

  @JsonValue
  public String line() {
    String doing =
        switch (state) {
          case ASKING -> "asks you";
          case ENDED -> "ended";
          case RUNNING -> "works";
          case WAITING -> "waits for an earlier part";
        };
    return "part " + id + " (" + repo + ") " + doing;
  }
}
