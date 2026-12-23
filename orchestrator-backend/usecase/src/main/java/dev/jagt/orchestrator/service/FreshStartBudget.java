package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * How many sessions a task started fresh for the context limit, held on the task's session record:
 * never one right after another, and past the cap the task stops, the count started again from
 * zero.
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
        TaskStop.Trigger.FRESH_STARTS,
        count + " sessions started fresh for the context limit, the cap is " + cap);
    return Verdict.CAPPED;
  }
}
