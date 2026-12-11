package dev.jagt.orchestrator.stand;

import dev.jagt.orchestrator.stand.replay.WorktreeSnapshots;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

final class BoardPoll {

  private static final List<String> KICKED =
      List.of(
          "verify",
          "master-review",
          "master-answer",
          "master-repo",
          "autoreview",
          "master-deploy",
          "deploy-check",
          "acceptance-check",
          "deploy-conflict",
          "code-review",
          "review-signals");
  private final StandSite site;
  private final LiveJagt live;
  private final Duration poll;
  private final WorktreeSnapshots snapshots;
  private Instant polled = StandClock.now();
  private @Nullable Duration slept;
  private boolean sweepsWaiting;

  BoardPoll(StandSite site, LiveJagt live, Duration poll) {
    this.site = site;
    this.live = live;
    this.poll = poll;
    this.snapshots = new WorktreeSnapshots(site.root());
  }

  void restart() {
    polled = StandClock.now();
  }

  @Nullable Duration slept() {
    return slept;
  }

  boolean sweepsWaiting() {
    return sweepsWaiting;
  }

  JsonNode tick(Timeline timeline) {
    StandClock.pause(poll);
    Instant now = StandClock.now();
    if (HostSleep.between(polled, now)) {
      slept = Duration.between(polled, now);
    }
    polled = now;
    StandBoard board = live.engine().board();
    KICKED.forEach(board::run);
    JsonNode tasks = board.tasks();
    JsonNode state = board.state();
    timeline.record(state, tasks);
    snapshots.take(state);
    timeline.windows(live.windows());
    BackendSignals signals = BackendSignals.read(site.root().resolve("jagt-backend.log"));
    timeline.masterReads(signals.masterReads());
    sweepsWaiting = signals.waitingReviewer();
    return tasks;
  }
}
