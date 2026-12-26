package dev.jagt.orchestrator.job.host;

import dev.jagt.orchestrator.config.home.InstalledJar;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.service.release.Releases;
import dev.jagt.orchestrator.service.release.Versions;
import java.nio.file.Files;
import java.time.Duration;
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
  private final ReleaseFeedRead feedRead;
  private final Releases releases;
  private final AutoUpgrade autoUpgrade;
  private final ReleaseStaging staging;

  public ReleaseCheckJob(
      HostMachine host,
      ReleaseFeedRead feedRead,
      Releases releases,
      AutoUpgrade autoUpgrade,
      ReleaseStaging staging) {
    this.autoUpgrade = autoUpgrade;
    this.host = host;
    this.feedRead = feedRead;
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
  public JobOutcome run() {
    host.jar().flatMap(InstalledJar::at).ifPresent(this::check);
    return JobOutcome.ran();
  }

  private void check(InstalledJar installed) {
    staging.sweepLeftovers(installed.root());
    feedRead.latest(latest -> keepNewer(installed, latest));
  }

  private void keepNewer(InstalledJar installed, Optional<String> latest) {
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
