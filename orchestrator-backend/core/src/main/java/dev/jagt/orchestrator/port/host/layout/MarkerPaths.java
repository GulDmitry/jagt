package dev.jagt.orchestrator.port.host.layout;

import dev.jagt.orchestrator.port.host.Layout;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;

/** The marks and small state files kept in the folder holding the state file. */
@RequiredArgsConstructor
public class MarkerPaths {

  private final Layout layout;

  /** A file or folder named {@code name} in the folder holding the state file. */
  public Path beside(String name) {
    return layout.stateFile().resolveSibling(name);
  }

  /** Present while `act` is stopped, whatever the configured mode says. */
  public Path actStopped() {
    return beside("act-stopped");
  }

  /** Present while the whole board is stopped; holds the epoch millis of the stop. */
  public Path boardStopped() {
    return beside("board-stopped");
  }

  /** The starts begun and not yet finished; a restart finds what it cut short. */
  public Path pendingStarts() {
    return beside("pending-starts.json");
  }

  /**
   * The tasks counted toward stopping `act`, one per line, present while the count is above zero.
   */
  public Path actStrikes() {
    return beside("act-strikes");
  }

  /**
   * The Master's token, drawn at each start: beside the state, so a read-only root still starts.
   */
  public Path token() {
    return beside("master-token");
  }

  /** The last moment this process was seen alive, rewritten every minute. */
  public Path alive() {
    return beside("alive");
  }

  /** The keys intake turned away, one per line. */
  public Path intakeTurnedAway() {
    return beside("intake-turned-away");
  }

  /** What each deploy's check by the checker {@code role} ended in, one line per task. */
  public Path checkerVerdicts(String role) {
    return beside(role + "-verdicts");
  }

  /** The hash of the lock files the setup of the flows of {@code role} last succeeded on. */
  public Path flowsSetup(String role) {
    return beside("setup-" + role);
  }

  /** The usage levels already told, with the period each was told in. */
  public Path usageAlerts() {
    return beside("usage-alerts.properties");
  }
}
