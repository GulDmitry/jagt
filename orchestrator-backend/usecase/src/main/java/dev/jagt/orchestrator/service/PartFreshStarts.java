package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.PartRun;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * How many sessions one part started fresh for the context limit, held on the part: never one right
 * after another, and past the cap the part asks the human while the other parts go on.
 */
@Service
@RequiredArgsConstructor
@Slf4j
class PartFreshStarts {

  private static final long SETTLING_MILLIS = Duration.ofMinutes(1).toMillis();

  private final ConfigService config;
  private final Clock clock;
  private final StateService state;

  /** OPEN counts the start asked for; a cause other than the context limit is never counted. */
  synchronized FreshStartBudget.Verdict admit(String taskId, String partId, String cause) {
    Optional<PartRun> held =
        state
            .task(taskId)
            .flatMap(task ->
                task.gate().parts().stream().filter(part -> part.id().equals(partId)).findFirst());
    if (!FreshReason.CONTEXT_LIMIT.cause().equals(cause) || held.isEmpty()) {
      return FreshStartBudget.Verdict.OPEN;
    }
    PartRun part = held.get();
    long now = clock.millis();
    if (now - part.freshStartAt() < SETTLING_MILLIS) {
      return FreshStartBudget.Verdict.TOO_SOON;
    }
    int cap = config.load().agent().freshStartCapOrDefault();
    if (part.freshStarts() >= cap) {
      return capped(taskId, part, cap);
    }
    replace(taskId, part.withFreshStarts(part.freshStarts() + 1).withFreshStartAt(now));
    return FreshStartBudget.Verdict.OPEN;
  }

  private FreshStartBudget.Verdict capped(String taskId, PartRun part, int cap) {
    int count = part.freshStarts() + 1;
    replace(
        taskId,
        part.withFreshStarts(0)
            .withFreshStartAt(0)
            .withAsks(
                "part "
                    + part.id()
                    + " started fresh for the context limit "
                    + count
                    + " times, the cap is "
                    + cap));
    log.atWarn()
        .setMessage("part fresh starts capped")
        .addKeyValue("task", taskId)
        .addKeyValue("key", part.id())
        .addKeyValue("repeats", count)
        .addKeyValue("limit", cap)
        .addKeyValue("cause", "the part's sessions passed the context limit again and again")
        .log();
    return FreshStartBudget.Verdict.CAPPED;
  }

  private void replace(String taskId, PartRun changed) {
    state.reduce(taskId, (reducer, task) -> reducer.books().partsSet(task, with(task, changed)));
  }

  private static List<PartRun> with(TaskState task, PartRun changed) {
    return task.gate().parts().stream()
        .map(part -> part.id().equals(changed.id()) ? changed : part)
        .toList();
  }
}
