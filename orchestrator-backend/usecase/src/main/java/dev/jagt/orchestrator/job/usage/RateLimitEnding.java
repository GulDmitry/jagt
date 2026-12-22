package dev.jagt.orchestrator.job.usage;

import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.port.agent.role.AgentWords;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.StopEndings;
import dev.jagt.orchestrator.service.usage.UsageLimits;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Ends the silence stop of a session whose turn failed on the usage limit once the reset its source
 * reported has passed, or a read that came after the failure shows no window at its limit.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class RateLimitEnding {

  private final UsageLimits limits;
  private final AgentWords words;
  private final StopEndings endings;
  private final StateService state;
  private final Clock clock;

  public void endIfReset(String taskId) {
    state
        .task(state.canonicalTaskId(taskId))
        .flatMap(this::failedOnLimit)
        .filter(this::resetPassed)
        .flatMap(_ -> endings.endOnReport(taskId))
        .ifPresent(ended ->
            log.atInfo()
                .setMessage("stop ended on usage reset")
                .addKeyValue("task", taskId)
                .addKeyValue("stop", ended.key())
                .log());
  }

  private Optional<Session.Halt> failedOnLimit(TaskState task) {
    TaskStop stop = task.work().stop();
    if (stop == null || stop.trigger() != TaskStop.Trigger.SILENT) {
      return Optional.empty();
    }
    String limit = words.rateLimitError();
    return Optional.ofNullable(task.work().session().halt())
        .filter(halt -> halt.kind() == Session.Halt.Kind.FAILED)
        .filter(halt -> !limit.isBlank() && limit.equalsIgnoreCase(causeOf(halt)));
  }

  private static String causeOf(Session.Halt halt) {
    String cause = halt.cause();
    return cause == null ? "" : cause.strip();
  }

  private boolean resetPassed(Session.Halt halt) {
    Optional<UsageLimits.Reading> reading = limits.last();
    Optional<SubscriptionUsage.Snapshot> snapshot =
        reading
            .map(UsageLimits.Reading::answer)
            .filter(SubscriptionUsage.Read.class::isInstance)
            .map(answer -> ((SubscriptionUsage.Read) answer).snapshot());
    if (snapshot.isEmpty()) {
      return false;
    }
    List<SubscriptionUsage.Window> exhausted = snapshot.get().exhausted();
    if (exhausted.isEmpty()) {
      return reading.get().at().toEpochMilli() > halt.at();
    }
    List<Instant> resets =
        exhausted.stream().flatMap(window -> window.resetsAt().stream()).toList();
    return resets.size() == exhausted.size()
        && resets.stream().noneMatch(reset -> reset.isAfter(clock.instant()));
  }
}
