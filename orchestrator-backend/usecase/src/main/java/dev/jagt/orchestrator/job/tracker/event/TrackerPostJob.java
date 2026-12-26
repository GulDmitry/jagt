package dev.jagt.orchestrator.job.tracker.event;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Sends the tracker writes a person approved or an event's post mode released. */
@Service
@RequiredArgsConstructor
public class TrackerPostJob implements BackgroundJob {

  private static final Duration EVERY = Duration.ofSeconds(15);

  private final TrackerPosts posts;

  @Override
  public String id() {
    return "tracker-post";
  }

  @Override
  public Serves serves() {
    return Serves.TRACKER;
  }

  @Override
  public String describe() {
    return "send the tracker writes that are approved or set to post";
  }

  @Override
  public Duration every() {
    return EVERY;
  }

  @Override
  public JobOutcome run() {
    posts.sendDue();
    return JobOutcome.ran();
  }
}
