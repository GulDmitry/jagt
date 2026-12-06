package dev.jagt.orchestrator.stand;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public final class StandRun implements AutoCloseable {

  private final StandSite site;
  private final @Nullable Path replayed;
  private final Instant began = StandClock.now();
  private final StandTeardown teardown;
  private final LiveJagt live;
  private final ScriptDriver driver;
  private final RunEvidence evidence;
  private final ReviewRounds reviews;

  StandRun(
      StandSite site,
      StandMarker marker,
      StandMode mode,
      JagtEngine jagt,
      @Nullable Path replayed,
      StandTeardown teardown,
      Duration poll) {
    this.site = site;
    this.replayed = replayed;
    this.teardown = teardown;
    live = new LiveJagt(site.root(), jagt, marker);
    evidence = new RunEvidence(site.root(), live);
    reviews = new ReviewRounds(site.host(), live, poll);
    driver = new ScriptDriver(site, mode, replayed, live, evidence, poll);
  }

  public static StandRun start(String scenario, StandMode mode) throws IOException {
    return StandLauncher.standard().start(scenario, mode, null, StandConfig.Posts.NONE);
  }

  /**
   * jagt as built, its sessions, reads and Master answered from {@code recording} instead of a
   * model.
   */
  public static StandRun replay(String scenario, StandMode mode, Path recording)
      throws IOException {
    return StandLauncher.standard().start(scenario, mode, recording, StandConfig.Posts.NONE);
  }

  public static StandRun replayReviewing(String scenario, Path recording, StandConfig.Posts posts)
      throws IOException {
    return StandLauncher.standard().start(scenario, StandMode.ACT, recording, posts);
  }

  public StandSite site() {
    return site;
  }

  LiveJagt jagt() {
    return live;
  }

  public RunEvidence evidence() {
    return evidence;
  }

  public ReviewRounds reviews() {
    return reviews;
  }

  public StandOutcome drive(Script script) {
    return driver.drive(script);
  }

  public void passed() {
    live.passed();
  }

  @Override
  public void close() throws IOException {
    try {
      shutDown();
    } finally {
      teardown.release();
    }
  }

  private void shutDown() throws IOException {
    Path root = site.root();
    Files.writeString(root.resolve("screens.log"), live.engine().inspection().screens());
    live.engine().close();
    site.host().close();
    site.awake().ifPresent(Process::destroy);
    StandTmux.kill(root);
    teardown.keep(root, live.marker(), driver.last(), replayed != null, began);
  }
}
