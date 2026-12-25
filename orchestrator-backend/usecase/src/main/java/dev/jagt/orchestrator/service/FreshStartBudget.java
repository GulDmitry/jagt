package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.StepPolicy.StopRow;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.Turn;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * How many sessions a task started fresh for the context limit, held on the task's session record:
 * never one right after another, and past the cap the task stops, the count started again from
 * zero. Also whether the memory fits one more session.
 */
@Service
@RequiredArgsConstructor
@Slf4j
class FreshStartBudget {

  private static final long SETTLING_MILLIS = Duration.ofMinutes(1).toMillis();

  private final ConfigService config;
  private final Clock clock;
  private final OwedStops owed;
  private final StateService state;
  private final StartGate gate;

  /**
   * Why the session due to start for the task waits for memory now, kept on its turn for the card
   * and ended on the read that finds room.
   */
  Optional<String> shortage(String taskId) {
    Optional<String> reason = gate.shortage();
    Optional<TaskState> task = state.task(taskId);
    if (task.isEmpty()) {
      return reason;
    }
    String held = task.get().work().turnOrNone().mark(Turn.START_WAITS);
    if (reason.isPresent() && !reason.get().equals(held)) {
      state.reduce(
          taskId, (reducer, t) -> reducer.books().marked(t, Turn.START_WAITS, reason.get()));
    } else if (reason.isEmpty() && held != null) {
      state.reduce(taskId, (reducer, t) -> reducer.books().unmarked(t, Turn.START_WAITS));
    }
    return reason;
  }

  enum Verdict {
    OPEN,
    TOO_SOON,
    CAPPED
  }

  /** OPEN counts the start asked for; a cause other than the context limit is never counted. */
  synchronized Verdict admit(String taskId, String cause) {
    Optional<TaskState> task = state.task(taskId);
    if (!FreshReason.CONTEXT_LIMIT.cause().equals(cause) || task.isEmpty()) {
      return Verdict.OPEN;
    }
    Session session = task.get().work().session();
    long now = clock.millis();
    if (now - session.freshStartAt() < SETTLING_MILLIS) {
      return Verdict.TOO_SOON;
    }
    int cap = config.load().agent().freshStartCapOrDefault();
    if (session.freshStarts() >= cap) {
      return capped(taskId, session.freshStarts(), cap);
    }
    state.reduce(
        taskId, (reducer, t) -> reducer.books().freshStartsSet(t, session.freshStarts() + 1, now));
    return Verdict.OPEN;
  }

  private Verdict capped(String taskId, int count, int cap) {
    state.reduce(taskId, (reducer, t) -> reducer.books().freshStartsSet(t, 0, 0));
    log.atWarn()
        .setMessage("fresh starts capped")
        .addKeyValue("task", taskId)
        .addKeyValue("repeats", count)
        .addKeyValue("limit", cap)
        .addKeyValue("cause", "the task's sessions passed the context limit again and again")
        .log();
    owed.owe(
        taskId,
        StopRow.FRESH_STARTS.due(
            count + " sessions started fresh for the context limit, the cap is " + cap));
    return Verdict.CAPPED;
  }
}
