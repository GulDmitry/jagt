package dev.jagt.orchestrator.service.report;

import dev.jagt.orchestrator.task.TaskState;
import java.util.Optional;

@FunctionalInterface
public interface RoundVerdict {

  /** The reviewer's verdict on the round the task stands at, in one word; empty where unread. */
  Optional<String> of(TaskState task);
}
