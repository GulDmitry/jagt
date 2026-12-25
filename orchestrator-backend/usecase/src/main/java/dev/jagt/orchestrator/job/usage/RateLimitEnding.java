package dev.jagt.orchestrator.job.usage;

import dev.jagt.orchestrator.flow.StepPolicy;
import dev.jagt.orchestrator.flow.StepPolicy.StopRow;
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
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Names the stop of a session whose turn failed on the usage limit, with the reset its source
 * reported, and ends it once that reset has passed, or a read that came after the failure shows no
 * window at its limit.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class RateLimitEnding {

  private static final DateTimeFormatter UTC_TIME =
      DateTimeFormatter.ofPattern("HH:mm 'UTC'").withZone(ZoneOffset.UTC);

  private static final Set<TaskStop.Trigger> ENDING =
      EnumSet.of(TaskStop.Trigger.SILENT, TaskStop.Trigger.USAGE_LIMIT);

  private final UsageLimits limits;
  private final AgentWords words;
  private final StopEndings endings;
  private final StateService state;
  private final Clock clock;

  /** {@code earned} as the usage-limit stop where the task's turn failed on the limit. */
  public TaskStop named(String taskId, TaskStop earned) {
    if (earned.trigger() != TaskStop.Trigger.SILENT) {
      return earned;
    }
    return state
        .task(state.canonicalTaskId(taskId))
        .flatMap(RateLimitEnding::haltOf)
        .filter(this::onLimit)
        .map(_ -> StepPolicy.stop(StopRow.USAGE_LIMIT.due(failure()), earned.at()))
        .orElse(earned);
  }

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

  private String failure() {
    return "its turn failed on the usage limit"
        + snapshot()
            .flatMap(SubscriptionUsage.Snapshot::fullUntil)
            .map(reset -> ", which resets at " + UTC_TIME.format(reset))
            .orElse(", its reset unread");
  }

  private Optional<Session.Halt> failedOnLimit(TaskState task) {
    TaskStop stop = task.work().stop();
    if (stop == null || !ENDING.contains(stop.trigger())) {
      return Optional.empty();
    }
    return haltOf(task).filter(this::onLimit);
  }

  private static Optional<Session.Halt> haltOf(TaskState task) {
    return Optional.ofNullable(task.work().session().halt());
  }

  private boolean onLimit(Session.Halt halt) {
    String limit = words.rateLimitError();
    return halt.kind() == Session.Halt.Kind.FAILED
        && !limit.isBlank()
        && limit.equalsIgnoreCase(causeOf(halt));
  }

  private static String causeOf(Session.Halt halt) {
    String cause = halt.cause();
    return cause == null ? "" : cause.strip();
  }

  private Optional<SubscriptionUsage.Snapshot> snapshot() {
    return limits
        .last()
        .map(UsageLimits.Reading::answer)
        .filter(SubscriptionUsage.Read.class::isInstance)
        .map(answer -> ((SubscriptionUsage.Read) answer).snapshot());
  }

  private boolean resetPassed(Session.Halt halt) {
    Optional<SubscriptionUsage.Snapshot> snapshot = snapshot();
    if (snapshot.isEmpty()) {
      return false;
    }
    if (snapshot.get().exhausted().isEmpty()) {
      return limits.last().orElseThrow().at().toEpochMilli() > halt.at();
    }
    Optional<Instant> reset = snapshot.get().fullUntil();
    return reset.isPresent() && !reset.get().isAfter(clock.instant());
  }
}
