package dev.jagt.orchestrator.job.host;

import dev.jagt.orchestrator.config.home.InstalledJar;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.ReleaseFeed;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.release.Releases;
import dev.jagt.orchestrator.service.release.Versions;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Keeps the newest release beside the running one, verified; switching is the upgrade command's or
 * the opt-in auto upgrade's. Only a jar running from {@code <root>/versions/<v>/} has anywhere to
 * keep it.
 */
@Service
@Slf4j
public class ReleaseCheckJob implements BackgroundJob {

  private static final String JAR = Versions.JAR;

  private final HostMachine host;
  private final ReleaseFeed feed;
  private final Reach reach;
  private final Releases releases;
  private final AutoUpgrade autoUpgrade;
  private final ReleaseStaging staging;

  public ReleaseCheckJob(
      HostMachine host,
      ReleaseFeed feed,
      Reach reach,
      Releases releases,
      AutoUpgrade autoUpgrade,
      ReleaseStaging staging) {
    this.autoUpgrade = autoUpgrade;
    this.host = host;
    this.feed = feed;
    this.reach = reach;
    this.releases = releases;
    this.staging = staging;
  }

  @Override
  public String id() {
    return "releasecheck";
  }

  @Override
  public String describe() {
    return "keep a newer release verified beside the running one";
  }

  @Override
  public Duration every() {
    return Duration.ofHours(1);
  }

  @Override
  public void run() {
    host.jar().flatMap(InstalledJar::at).ifPresent(this::check);
  }

  private void check(InstalledJar installed) {
    staging.sweepLeftovers(installed.root());
    Optional<String> latest;
    try {
      latest = feed.latest();
      reach.reached(feed.driver(), feed.host());
    } catch (IOException e) {
      reach.marked(
          new ReachLost(
              feed.driver(),
              feed.host(),
              List.of(),
              feed.driver() + " cannot read the release feed on " + feed.host()));
      log.atWarn()
          .setMessage("release read failed")
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "no newer release looked for until the next run")
          .setCause(e)
          .log();
      return;
    }
    Optional<String> newest =
        latest.filter(version -> ReleaseVersionOrder.newer(version, installed.version()));
    newest
        .filter(version -> !Files.exists(installed.versions().resolve(version).resolve(JAR)))
        .ifPresent(version -> staging.keep(installed.versions(), version));
    newest
        .filter(version -> Files.exists(installed.versions().resolve(version).resolve(JAR)))
        .ifPresentOrElse(version -> releases.keep(installed.root(), version), releases::keepNone);
    autoUpgrade.attempt();
  }
}
