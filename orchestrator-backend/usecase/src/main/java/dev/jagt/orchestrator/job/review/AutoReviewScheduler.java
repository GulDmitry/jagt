package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.git.SweepFetches;
import dev.jagt.orchestrator.service.review.AutoReviewCadence;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.time.Clock;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Polls the request of every task that HAS one through the SHARED {@link ReviewSweepService}, so an
 * unattended poll can do no more than a human asking for one. What the task is doing meanwhile
 * decides nothing — see {@link AutoReviewCadence#polls}.
 */
@Service
@RequiredArgsConstructor
public class AutoReviewScheduler implements BackgroundJob {
  private final StateService stateService;
  private final ConfigService configService;
  private final AutoReviewPolls polls;
  private final Clock clock;

  @Override
  public String id() {
    return "autoreview";
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public String describe() {
    return "poll the review request of every task out for review, and relay the round to its agent";
  }

  @Override
  public Duration every() {
    return Duration.ofMinutes(1);
  }

  @Override
  public JobOutcome run() {
    AutoReviewCadence cadence = AutoReviewCadence.from(configService.load().autoReview());
    if (!cadence.enabled()) {
      return JobOutcome.skipped("auto-review is off");
    }
    long now = clock.millis();
    var tasks = stateService.tasks();
    SweepFetches fetches = SweepFetches.create();
    tasks.forEach((taskId, task) -> sweepTask(taskId, task, cadence, now, fetches));
    return JobOutcome.ran();
  }

  private void sweepTask(
      String taskId, TaskState task, AutoReviewCadence cadence, long now, SweepFetches fetches) {
    // A task the poller has no business with any more re-arms its pings.
    if (!cadence.polls(task)) {
      ToldOnce told = task.round().toldOrNone();
      if (told.has(ToldOnce.Kind.REVIEW_WINDOW) || told.has(ToldOnce.Kind.REVIEW_UNREAD)) {
        stateService.reduce(
            taskId,
            (reducer, t) ->
                reducer
                    .gates()
                    .untold(t, ToldOnce.Kind.REVIEW_WINDOW, ToldOnce.Kind.REVIEW_UNREAD));
      }
      return;
    }
    switch (decide(task, cadence, now)) {
      case WINDOW_ELAPSED -> {
        // Keyed by the WINDOW: another round starts a new one without ever leaving
        // CI_POLLING.
        String window = String.valueOf(task.round().mrCreatedAt());
        if (!task.round().toldOrNone().said(ToldOnce.Kind.REVIEW_WINDOW, window)) {
          stateService.reduce(
              taskId, (reducer, t) -> reducer.gates().told(t, ToldOnce.Kind.REVIEW_WINDOW, window));
        }
      }
      case POLL -> poll(taskId, task.ticket().alias(), task.round().mrCreatedAt(), fetches);
      default -> {}
    }
  }

  /** Pure poll decision, taken from the WATCH every human surface shows. */
  static Action decide(TaskState task, AutoReviewCadence cadence, long now) {
    AutoReviewWatch watch = cadence.watch(task, now);
    return switch (watch.state()) {
      case WINDOW_ELAPSED -> Action.WINDOW_ELAPSED;
      case WATCHING -> watch.nextPollAt() <= now ? Action.POLL : Action.SKIP;
      case NONE, OFF_FOR_TASK, NO_ROUND, LOOP_STOPPED -> Action.SKIP;
    };
  }

  private void poll(String taskId, @Nullable String alias, long round, SweepFetches fetches) {
    polls.start(
        taskId,
        alias,
        round,
        fetches,
        () ->
            stateService.reduce(
                taskId, (reducer, t) -> reducer.records().polledAt(t, clock.millis())));
  }

  enum Action {
    SKIP,
    POLL,
    WINDOW_ELAPSED
  }
}
