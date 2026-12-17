package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.time.Clock;
import java.util.Map;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/** The state a reported status writes: its line, its turn's end and the checkers it declines. */
@RequiredArgsConstructor
public final class ReportWrites {

  private final Clock clock;
  private final Checkers checkers;

  TaskState reportedState(
      TaskReducer reducer,
      TaskState task,
      TaskStatus status,
      AgentReport means,
      @Nullable String message,
      Predicate<TaskState> verificationOwed) {
    TaskMove.Reported move =
        new TaskMove.Reported(status, !means.asks() && verificationOwed.test(task));
    TaskState said =
        reducer.reduce(
            reducer.turns().said(task, means),
            move,
            lineOf(task, means, message),
            false,
            clock.millis());
    return declined(reducer, said, means, status);
  }

  private TaskState declined(
      TaskReducer reducer, TaskState said, AgentReport means, TaskStatus status) {
    TaskState declined = said;
    for (Map.Entry<String, CheckerPhase> checker : checkers.of(said).entrySet()) {
      if (checker.getValue() == CheckerPhase.ROUND_OPEN) {
        declined =
            reducer
                .deploys()
                .checkerDeclined(declined, checker.getKey(), means, status, clock.millis());
      }
    }
    return declined;
  }

  /**
   * A question still reaches the card; once one is behind, the line falls back to the status's own.
   */
  private static @Nullable String lineOf(
      TaskState task, AgentReport means, @Nullable String message) {
    if (!StatusSets.holdsItsLine(task.standing().status()) || means.asks()) {
      return message;
    }
    return task.standing().report().asks() ? null : task.standing().message();
  }
}
