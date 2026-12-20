package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.Move;
import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.flow.view.Owner;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.service.HandBack;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * The human is tapped once each time a task's move becomes theirs, or what the tap says of it
 * changes, and only once it has stood for {@link #SETTLE}: a move a machine presses on within that
 * time was never theirs.
 */
@Service
@RequiredArgsConstructor
public class YourMoveJob implements BackgroundJob {

  private final StateService stateService;
  private final Notifications notifications;
  private final HandBack handBack;
  private final Clock clock;
  private final FlowRules rules;

  /** A task first seen after a restart counts as told, so a restart pings nobody. */
  private final Map<String, Standing> seen = new ConcurrentHashMap<>();

  static final Duration SETTLE = Duration.ofSeconds(5);

  private static final String STILL = " (still waiting)";

  static final Duration REMIND = Duration.ofHours(1);

  @Override
  public String id() {
    return "your-move";
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public String describe() {
    return "tap you once when a task's move becomes yours";
  }

  @Override
  public Duration every() {
    return Duration.ofSeconds(2);
  }

  @Override
  public void run() {
    Map<String, TaskState> tasks = stateService.tasks();
    seen.keySet().retainAll(tasks.keySet());
    tasks.forEach(this::watch);
  }

  private void watch(String taskId, TaskState task) {
    RoundState round = handBack.round(task);
    Facts projected = Facts.projected(task);
    Move move =
        Move.forTask(
            rules,
            task.standing().status(),
            projected.withDelivery(projected.delivery().withShippedNoRequest(round.requestless())),
            round,
            false);
    String title = title(task.standing().status(), round);
    String banner = banner(move.hint(), round);
    Optional<String> yours =
        move.owner() == Owner.YOU ? Optional.of(title + "\n" + banner) : Optional.empty();
    Instant now = clock.instant();
    Standing before = seen.get(taskId);
    Standing standing =
        before != null && before.yours().equals(yours)
            ? before
            : new Standing(yours, now, before == null || yours.isEmpty(), now);
    boolean settled = !standing.told() && !now.isBefore(standing.since().plus(SETTLE));
    boolean waiting =
        standing.told()
            && yours.isPresent()
            && asksOrPlans(task, round)
            && !now.isBefore(standing.toldAt().plus(REMIND));
    if (settled || waiting) {
      seen.put(taskId, new Standing(yours, standing.since(), true, now));
      notifications.send(
          Notification.fromAgent(
              Point.YOUR_MOVE.id(), taskId, waiting ? title + STILL : title, banner));
      return;
    }
    seen.put(taskId, standing);
  }

  private static boolean asksOrPlans(TaskState task, RoundState round) {
    return round.report().asks() || StageStatuses.holdsPlan(task.standing().status());
  }

  private static String title(TaskStatus status, RoundState round) {
    return round.report().asks() ? "needs input" : status.name().toLowerCase(Locale.ROOT);
  }

  private static String banner(String hint, RoundState round) {
    return round.draftedReplies() ? hint + " — drafted replies wait in review_replies.md" : hint;
  }

  private record Standing(Optional<String> yours, Instant since, boolean told, Instant toldAt) {}
}
