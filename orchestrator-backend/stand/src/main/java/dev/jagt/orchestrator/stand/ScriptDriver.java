package dev.jagt.orchestrator.stand;

import dev.jagt.orchestrator.stand.replay.ReplayLog;
import dev.jagt.orchestrator.stand.replay.WorktreeSnapshots;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.opentest4j.TestAbortedException;
import tools.jackson.databind.JsonNode;

final class ScriptDriver {

  private static final Duration PIPELINE = Duration.ofSeconds(1);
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
  private static final Duration STALL = Duration.ofMinutes(15);

  private final StandSite site;
  private final StandMode mode;
  private final @Nullable Path replayed;
  private final LiveJagt live;
  private final RunEvidence evidence;
  private final Duration poll;
  private final WorktreeSnapshots snapshots;
  private Instant polled = StandClock.now();
  private @Nullable Duration slept;
  private @Nullable StandOutcome last;
  private boolean resting;
  private boolean sweepsWaiting;
  private @Nullable RunEnd end;

  ScriptDriver(
      StandSite site,
      StandMode mode,
      @Nullable Path replayed,
      LiveJagt live,
      RunEvidence evidence,
      Duration poll) {
    this.site = site;
    this.mode = mode;
    this.replayed = replayed;
    this.live = live;
    this.evidence = evidence;
    this.poll = poll;
    this.snapshots = new WorktreeSnapshots(site.root());
  }

  @Nullable StandOutcome last() {
    return last;
  }

  StandOutcome drive(Script script) {
    Path root = site.root();
    Timeline timeline =
        new Timeline(root.resolve("timeline.log"), new ContextRelays(StandBooks.at(root).brief()));
    final Pipelines pipelines = new Pipelines(site.store(), PIPELINE);
    final HumanStub human = new HumanStub(mode);
    end = new RunEnd(mode, script.expectsConflict(), script.conflictStepComes());
    StandWorld world = new World(timeline, script.ref());
    List<WorldEvent> pending = new ArrayList<>(script.events());
    Instant start = StandClock.now();
    timeline.note(
        "open "
            + script.ref()
            + " answered "
            + live.engine()
                .board()
                .open(script.ref(), "proj", script.launchMode())
                .toString()
                .replaceAll("\\s+", " "));
    Instant deadline = start.plus(script.timeout());
    polled = StandClock.now();
    while (going(script, timeline, deadline, !pending.isEmpty())) {
      JsonNode board = tick(timeline);
      pipelines.passDue(timeline);
      pending.removeIf(event -> event.fire(world));
      human.take(board, live.engine().board(), timeline);
      resting = human.nothingToPress(board);
    }
    Instant settled = StandClock.now().plus(script.settle());
    while (replayed == null
        && slept == null
        && timeline.latest().lastStatus().equals(script.until())
        && StandClock.now().isBefore(settled)) {
      tick(timeline);
    }
    StandOutcome outcome = outcomeOf(script, timeline, start, pending.size());
    last = outcome;
    if (outcome.suspended()) {
      timeline.note("host suspended: " + outcome.detail());
      throw new TestAbortedException(
          "stand run " + live.marker().scenario() + " ended, " + outcome.describe());
    }
    return outcome;
  }

  private StandOutcome outcomeOf(Script script, Timeline timeline, Instant start, int unfired) {
    Optional<Timeline.Stop> stop = timeline.latest().stop();
    StandOutcome.Ending ending =
        StandOutcome.Ending.of(
            timeline.latest().lastStatus().equals(script.until()),
            slept != null,
            stop.isPresent(),
            held(timeline),
            Objects.requireNonNull(end).waitingReviewer(sweepsWaiting, timeline),
            timeline.stalledFor(STALL));
    String detail =
        switch (ending) {
          case SUSPENDED ->
              Objects.requireNonNull(slept).toSeconds()
                  + "s between two polls, the host was suspended";
          case STOPPED -> stop.get().trigger() + ": " + stop.get().evidence();
          default -> "";
        };
    return new StandOutcome(
        timeline.latest().lastStatus(),
        timeline.latest().lastOwner(),
        Duration.between(start, StandClock.now()),
        timeline.tail(20),
        site.root(),
        ending,
        detail,
        new StandOutcome.Signals(
            stop.map(Timeline.Stop::trigger).orElse(""), timeline.latest().lastReport(), unfired));
  }

  private boolean held(Timeline timeline) {
    return Objects.requireNonNull(end).held(timeline, resting);
  }

  private boolean going(Script script, Timeline timeline, Instant deadline, boolean eventsPending) {
    if (slept != null || timeline.latest().stop().isPresent()) {
      return false;
    }
    if (replayed != null) {
      ReplayLog replay = evidence.replayLog();
      boolean done =
          replay.drained()
              && timeline.latest().lastStatus().equals(script.until())
              && (!acceptanceRecorded() || "accepted".equals(evidence.statusLabel(script.ref())));
      return replay.divergences().isEmpty() && !done && StandClock.now().isBefore(deadline);
    }
    return !Objects.requireNonNull(end)
            .reached(timeline.latest().lastStatus().equals(script.until()), eventsPending, timeline)
        && withinTime(timeline, deadline)
        && !held(timeline)
        && !end.waitingReviewer(sweepsWaiting, timeline);
  }

  private static boolean withinTime(Timeline timeline, Instant deadline) {
    return StandClock.now().isBefore(deadline) && !timeline.stalledFor(STALL);
  }

  private boolean acceptanceRecorded() {
    try {
      return Files.readString(replayed).contains("\"kind\":\"ACCEPTANCE_CHECK\"");
    } catch (IOException e) {
      throw new StandFailure("cannot read the recording " + replayed, e);
    }
  }

  private JsonNode tick(Timeline timeline) {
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

  private final class World implements StandWorld {

    private final Timeline timeline;
    private final String task;

    private World(Timeline timeline, String task) {
      this.timeline = timeline;
      this.task = task;
    }

    @Override
    public StandStore store() {
      return site.store();
    }

    @Override
    public StandProject project() {
      return site.project();
    }

    @Override
    public Path scratch(String name) {
      return site.root().resolve(name);
    }

    @Override
    public void note(String event) {
      timeline.note(event);
    }

    @Override
    public int relaysSeen() {
      return timeline.relays().relaysSeen();
    }

    @Override
    public void say(String line) {
      live.engine().board().say(task, line);
    }

    @Override
    public void restart(Restart how) {
      live.restart(how);
    }
  }
}
